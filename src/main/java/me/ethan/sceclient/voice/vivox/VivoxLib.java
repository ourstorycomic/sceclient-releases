package me.ethan.sceclient.voice.vivox;

import com.sun.jna.*;
import com.sun.jna.ptr.PointerByReference;
import java.util.Arrays;
import java.util.List;

/**
 * JNA Wrapper for Unity Vivox Core SDK (C++).
 */
public interface VivoxLib extends Library {
    VivoxLib INSTANCE = (VivoxLib) Native.loadLibrary("vivoxsdk", VivoxLib.class);

    // --- Core Lifecycle ---
    int vx_initialize(vx_sdk_config_t config);
    int vx_uninitialize();
    
    // --- Connector & Session Logic ---
    int vx_issue_connector_create(String connector_handle, String server_url, PointerByReference request_handle);
    int vx_issue_account_login(String connector_handle, String account_handle, String account_name, String account_password, PointerByReference request_handle);
    
    // --- 3D Positional Audio ---
    int vx_set_3d_position(
        String session_handle, 
        vx_3d_position_t speaker_pos, 
        vx_3d_position_t listener_pos, 
        vx_3d_position_t listener_at, 
        vx_3d_position_t listener_up
    );

    // --- Structures ---
    class vx_sdk_config_t extends Structure {
        public int sdk_lock_callbacks = 1;
        public int message_pool_size = 128;
        public Pointer p_log_func = null;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("sdk_lock_callbacks", "message_pool_size", "p_log_func");
        }
    }

    class vx_3d_position_t extends Structure {
        public double x;
        public double y;
        public double z;

        public vx_3d_position_t() {}
        public vx_3d_position_t(double x, double y, double z) {
            this.x = x; this.y = y; this.z = z;
        }

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("x", "y", "z");
        }
    }

    class vx_req_account_login_t extends Structure {
        public String connector_handle;
        public String account_handle;
        public String account_name;
        public String accessToken;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("connector_handle", "account_handle", "account_name", "accessToken");
        }
    }

    class vx_req_session_create_t extends Structure {
        public String connector_handle;
        public String account_handle;
        public String sessiongroup_handle;
        public String session_handle;
        public String uri;
        public String accessToken;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("connector_handle", "account_handle", "sessiongroup_handle", "session_handle", "uri", "accessToken");
        }
    }
}
