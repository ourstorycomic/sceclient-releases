// Minimal Vivox bridge DLL for SCEClient (Vivox Core SDK 5.27).
// Build as x64 DLL and place `sce_vivox_bridge.dll` where Java can load it.

// IMPORTANT (Visual Studio):
// - Disable precompiled headers for this file, or remove any `#include "pch.h"` you added.

#include <Vxc.h>
#include <VxcTypes.h>
#include <VxcRequests.h>
#include <VxcResponses.h>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <string>

static VX_HANDLE g_connector = nullptr;
static VX_HANDLE g_account = nullptr;
static VX_COOKIE g_connector_cookie = nullptr;
static const char* kApplicationId = "SCE"; // must be <= 3 alphanumeric chars
static const char* kSessionGroupHandle = "sce_sg";
static const char* kSessionHandle = "sce_session";
static unsigned long long g_tokenSerial = 1;

static long long sleep_ms(unsigned long long ms) {
    return vx_sleep_milli_seconds(ms);
}

static vx_resp_base_t* as_resp(vx_message_base_t* msg) {
    if (!msg) return nullptr;
    if (msg->type != msg_response) return nullptr;
    return reinterpret_cast<vx_resp_base_t*>(msg);
}

static int wait_for_response(vx_response_type wanted, vx_message_base_t** outMsg, int maxWaitMs) {
    const int stepMs = 50;
    int waited = 0;
    while (waited < maxWaitMs) {
        vx_message_base_t* msg = nullptr;
        while (vx_get_message(&msg) == 0 && msg) {
            vx_resp_base_t* resp = as_resp(msg);
            if (resp && resp->type == wanted) {
                *outMsg = msg; // caller must vx_destroy_message
                return 0;
            }
            vx_destroy_message(msg);
            msg = nullptr;
        }
        sleep_ms(stepMs);
        waited += stepMs;
    }
    return -1; // timeout
}

static void cleanup_vivox_on_init_failure() {
    // Reset exported handles first to keep other calls from using stale state.
    g_connector = nullptr;
    g_account = nullptr;
    g_connector_cookie = nullptr;

    // Reset SDK internals so the next init attempt starts clean.
    if (vx_is_initialized() != 0) {
        vx_uninitialize();
    }
}

static std::string build_from_uri(const char* acctName, const char* domain) {
    // Vivox expects from_uri in SIP form: "sip:{acct_name}@{realm}"
    // where acct_name already looks like ".issuer.user.".
    std::string from = "sip:";
    from += (acctName ? acctName : "");
    from += "@";
    from += (domain ? domain : "");
    return from;
}

extern "C" {

    __declspec(dllexport)
        void sce_vivox_token_free(char* token) {
        if (token) {
            vx_free(token);
        }
    }

    __declspec(dllexport)
        char* sce_vivox_generate_login_token(const char* issuer,
                                              const char* tokenKey,
                                              const char* acctName,
                                              const char* domain) {
        std::string fromUri = build_from_uri(acctName, domain);
        const char* vxa = "login";
        const char* subject = nullptr; // matches SDK samples (empty subject -> NULL)
        const char* toUri = nullptr;   // matches SDK samples (login -> to_uri NULL)
        const unsigned char* keyBytes = reinterpret_cast<const unsigned char*>(tokenKey ? tokenKey : "");
        size_t keyLen = tokenKey ? std::strlen(tokenKey) : 0;

        char* tmp = vx_debug_generate_token(
                issuer ? issuer : "",
                vx_time_t(-1),
                vxa,
                g_tokenSerial++,
                subject,
                fromUri.c_str(),
                toUri,
                keyBytes,
                keyLen);
        return tmp; // caller must call sce_vivox_token_free
    }

    __declspec(dllexport)
        char* sce_vivox_generate_join_token(const char* issuer,
                                              const char* tokenKey,
                                              const char* acctName,
                                              const char* channelUri,
                                              const char* domain) {
        std::string fromUri = build_from_uri(acctName, domain);
        const char* vxa = "join";
        const char* subject = nullptr; // matches SDK samples
        const char* toUri = channelUri; // expected to already be SIP "sip:...@domain"
        const unsigned char* keyBytes = reinterpret_cast<const unsigned char*>(tokenKey ? tokenKey : "");
        size_t keyLen = tokenKey ? std::strlen(tokenKey) : 0;

        char* tmp = vx_debug_generate_token(
                issuer ? issuer : "",
                vx_time_t(-1),
                vxa,
                g_tokenSerial++,
                subject,
                fromUri.c_str(),
                toUri,
                keyBytes,
                keyLen);
        return tmp; // caller must call sce_vivox_token_free
    }

    __declspec(dllexport)
        int sce_vivox_init(const char* acct_mgmt_server)
    {
        // Initialize SDK (preferred call is vx_initialize3).
        vx_sdk_config_t cfg{};
        int rc = vx_get_default_config3(&cfg, sizeof(cfg));
        if (rc != 0) return rc;
        cfg.initial_log_level = log_info;
        if (vx_is_initialized() == 0) {
            rc = vx_initialize3(&cfg, sizeof(cfg));
            if (rc != 0) return rc;
        }

        vx_req_connector_create_t* req = nullptr;
        rc = vx_req_connector_create_create(&req);
        if (rc != 0) {
            cleanup_vivox_on_init_failure();
            return rc;
        }

        req->acct_mgmt_server = vx_strdup(acct_mgmt_server);

        // Vivox sample sets application + request cookie; leaving them unset can lead
        // to VX_E_INVALID_ARGUMENT (1008) on connector_create.
        req->application = vx_strdup(kApplicationId);

        VX_COOKIE cookie = nullptr;
        rc = vx_cookie_create("sce_connector_cookie", &cookie);
        if (rc != 0) {
            cleanup_vivox_on_init_failure();
            return rc;
        }

        req->base.cookie = cookie;
        g_connector_cookie = cookie; // free later if needed; uninitialize will clean up internal state.

        // Connector handle must match the cookie value (same as SDK samples).
        req->connector_handle = vx_strdup(cookie);

        // Keep defaults explicit to avoid invalid/uninitialized request fields.
        req->minimum_port = 0;
        req->maximum_port = 0;
        req->attempt_stun = attempt_stun_unspecified;
        req->mode = connector_mode_normal;
        req->session_handle_type = session_handle_type_unique;

        req->log_level = (int)log_info;
        req->max_calls = 16;
        unsigned int codecs = vx_get_default_codecs_mask();
        if (codecs == 0) {
            // Fallback: avoid sending an invalid/empty codec mask.
            codecs = vx_codec_opus40;
        }
        req->configured_codecs = codecs;

        int count = 0;
        rc = vx_issue_request3(&req->base, &count);
        if (rc != 0) {
            cleanup_vivox_on_init_failure();
            return rc;
        }

        vx_message_base_t* msg = nullptr;
        rc = wait_for_response(resp_connector_create, &msg, 5000);
        if (rc != 0) {
            cleanup_vivox_on_init_failure();
            return rc;
        }

        vx_resp_base_t* base = as_resp(msg);
        if (!base) {
            vx_destroy_message(msg);
            cleanup_vivox_on_init_failure();
            return -2;
        }
        if (base->return_code != 0) {
            int err = base->status_code;
            // Avoid dereferencing SDK string pointers here; they can be invalid
            // in some failure paths.
            std::fprintf(stderr, "[sce_vivox_bridge] connector_create failed err=%d\n", err);
            vx_destroy_message(msg);
            cleanup_vivox_on_init_failure();
            return err;
        }

        auto* c = reinterpret_cast<vx_resp_connector_create_t*>(msg);
        g_connector = c->connector_handle;
        vx_destroy_message(msg);
        return 0;
    }

    __declspec(dllexport)
        int sce_vivox_login(const char* acct_name, const char* display_name, const char* access_token)
    {
        if (!g_connector) return -10;

        vx_req_account_anonymous_login_t* req = nullptr;
        int rc = vx_req_account_anonymous_login_create(&req);
        if (rc != 0) return rc;

        req->connector_handle = g_connector;
        req->displayname = vx_strdup(display_name);
        req->participant_property_frequency = 100; // default behavior
        // Required by SDK samples to enable buddy/presence functionality.
        // Leaving this uninitialized can cause SDK to reject or crash on some paths.
        req->enable_buddies_and_presence = 1;
        req->buddy_management_mode = mode_application;
        req->enable_presence_persistence = 1;
        // Keep optional arrays explicitly NULL to avoid any uninitialized SDK access.
        req->initial_buddy_uris = nullptr;
        req->initial_blocked_uris = nullptr;
        req->initial_blocked_uris_presence_only = nullptr;
        req->initial_allowed_uris = nullptr;
        req->languages = nullptr;
        req->acct_name = vx_strdup(acct_name);
        req->access_token = vx_strdup(access_token);

        int count = 0;
        rc = vx_issue_request3(&req->base, &count);
        if (rc != 0) return rc;

        vx_message_base_t* msg = nullptr;
        rc = wait_for_response(resp_account_anonymous_login, &msg, 5000);
        if (rc != 0) return rc;

        vx_resp_base_t* base = as_resp(msg);
        if (!base) {
            vx_destroy_message(msg);
            return -2;
        }
        if (base->return_code != 0) {
            int err = base->status_code;
            vx_destroy_message(msg);
            return err;
        }

        auto* lr = reinterpret_cast<vx_resp_account_anonymous_login_t*>(msg);
        g_account = lr->account_handle;
        vx_destroy_message(msg);
        return 0;
    }

    __declspec(dllexport)
        int sce_vivox_join_channel(const char* channel_uri, const char* access_token)
    {
        if (!g_account) return -11;

        // Create session group
        vx_req_sessiongroup_create_t* sg_req = nullptr;
        int rc = vx_req_sessiongroup_create_create(&sg_req);
        if (rc != 0) return rc;
        sg_req->account_handle = g_account;
        sg_req->sessiongroup_handle = vx_strdup(kSessionGroupHandle);
        int count = 0;
        rc = vx_issue_request3(&sg_req->base, &count);
        if (rc != 0) return rc;

        // Add session (join channel)
        vx_req_sessiongroup_add_session_t* s_req = nullptr;
        rc = vx_req_sessiongroup_add_session_create(&s_req);
        if (rc != 0) return rc;
        s_req->sessiongroup_handle = vx_strdup(kSessionGroupHandle);
        s_req->session_handle = vx_strdup(kSessionHandle);
        s_req->uri = vx_strdup(channel_uri);
        s_req->connect_audio = 1;
        s_req->access_token = vx_strdup(access_token);
        rc = vx_issue_request3(&s_req->base, &count);
        return rc;
    }

    // Update speaker/listener position so Vivox can attenuate by distance (3D positional audio).
    __declspec(dllexport)
        int sce_vivox_set_3d_position(double posX, double posY, double posZ, double atX, double atY, double atZ)
    {
        if (!g_account) return -20;

        // Normalize "at" vector; if invalid, fall back to Vivox default forward (0,0,-1).
        double len = atX * atX + atY * atY + atZ * atZ;
        if (len <= 0.000001) {
            atX = 0.0; atY = 0.0; atZ = -1.0;
            len = 1.0;
        }
        len = std::sqrt(len);
        atX /= len;
        atY /= len;
        atZ /= len;

        // speaker/listener up is fixed to world up (0,1,0), then compute left = up x at.
        const double upX = 0.0, upY = 1.0, upZ = 0.0;
        double leftX = upY * atZ - upZ * atY;
        double leftY = upZ * atX - upX * atZ;
        double leftZ = upX * atY - upY * atX;

        // Normalize left; if degenerate, fall back to Vivox default left (-1,0,0).
        double llen = leftX * leftX + leftY * leftY + leftZ * leftZ;
        if (llen <= 0.000001) {
            leftX = -1.0; leftY = 0.0; leftZ = 0.0;
        }
        else {
            llen = std::sqrt(llen);
            leftX /= llen;
            leftY /= llen;
            leftZ /= llen;
        }

        vx_req_session_set_3d_position_t* req = nullptr;
        int rc = vx_req_session_set_3d_position_create(&req);
        if (rc != 0) return rc;

        req->session_handle = vx_strdup(kSessionHandle);

        // Speaker and listener at same point (game camera = mouth/ears).
        req->speaker_position[0] = posX;
        req->speaker_position[1] = posY;
        req->speaker_position[2] = posZ;

        req->listener_position[0] = posX;
        req->listener_position[1] = posY;
        req->listener_position[2] = posZ;

        // Velocities = 0 (can be extended later if needed).
        req->speaker_velocity[0] = 0.0;
        req->speaker_velocity[1] = 0.0;
        req->speaker_velocity[2] = 0.0;

        req->listener_velocity[0] = 0.0;
        req->listener_velocity[1] = 0.0;
        req->listener_velocity[2] = 0.0;

        req->speaker_at_orientation[0] = atX;
        req->speaker_at_orientation[1] = atY;
        req->speaker_at_orientation[2] = atZ;

        req->speaker_up_orientation[0] = upX;
        req->speaker_up_orientation[1] = upY;
        req->speaker_up_orientation[2] = upZ;

        req->speaker_left_orientation[0] = leftX;
        req->speaker_left_orientation[1] = leftY;
        req->speaker_left_orientation[2] = leftZ;

        req->listener_at_orientation[0] = atX;
        req->listener_at_orientation[1] = atY;
        req->listener_at_orientation[2] = atZ;

        req->listener_up_orientation[0] = upX;
        req->listener_up_orientation[1] = upY;
        req->listener_up_orientation[2] = upZ;

        req->listener_left_orientation[0] = leftX;
        req->listener_left_orientation[1] = leftY;
        req->listener_left_orientation[2] = leftZ;

        req->type = orientation_default;
        req->req_disposition_type = req_disposition_no_reply_required;

        int count = 0;
        return vx_issue_request3(&req->base, &count);
    }

    __declspec(dllexport)
        int sce_vivox_set_mute(int muted)
    {
        if (!g_connector) return -12;
        vx_req_connector_mute_local_mic_t* req = nullptr;
        int rc = vx_req_connector_mute_local_mic_create(&req);
        if (rc != 0) return rc;
        req->connector_handle = g_connector;
        req->mute_level = muted ? 1 : 0;
        int count = 0;
        return vx_issue_request3(&req->base, &count);
    }

    __declspec(dllexport)
        void sce_vivox_shutdown()
    {
        if (g_connector_cookie) {
            vx_cookie_free(&g_connector_cookie);
            g_connector_cookie = nullptr;
        }
        vx_uninitialize();
        g_connector = nullptr;
        g_account = nullptr;
    }

} // extern "C"
