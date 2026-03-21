## Hướng dẫn tích hợp Vivox cho SCEClient (Bridge C++ + Java)

Mục tiêu: làm voice chat Vivox chạy **đúng chuẩn SDK 5.27**, ổn định, ít lỗi nhất.  
Cách làm: dùng một DLL C++ nhỏ (bridge) gọi SDK Vivox, rồi Java gọi DLL này qua JNA.

Thư mục này đã được tạo sẵn:

- `native/vivox/README_vivox_bridge.md` (file bạn đang đọc)
- **Bạn có thể tạo thêm project C++ ngay trong hoặc ngoài repo; quan trọng là build ra DLL và copy vào thư mục chạy game.**

---

## 1. Chuẩn bị SDK Vivox

Bạn đã có SDK tại:

- `C:\Users\PHUONG\OneDrive\Máy tính\vivox-sdk-5.27.1.33971.8937049b\`

Để dễ quản lý, nên copy SDK này vào trong repo (không bắt buộc nhưng khuyến khích):

- Gợi ý: copy nguyên thư mục SDK vào:
  - `d:\SCEClient\vivox-sdk-5.27.1.33971.8937049b\`

Trong SDK này có:

- `SDK\include\` → chứa `Vxc.h`, `VxcRequests.h`, `VxcResponses.h`…
- `SDK\lib\` → chứa `vivoxsdk.dll`, `.lib` các kiểu.

---

## 2. Tạo project C++ DLL (bridge)

### 2.1. Tạo project

1. Mở **Visual Studio** (2019/2022).
2. Tạo project mới:
  - Loại: **Class Library (DLL)** / **Dynamic-Link Library (DLL)** (C++).
  - Tên gợi ý: `sce_vivox_bridge`.
  - Đặt vị trí project ở đâu cũng được, ví dụ:
    - `d:\SCEClient\native\vivox\cpp-project\`
3. Xóa file `.cpp` mặc định (nếu muốn) và **tạo file mới**:
  - `sce_vivox_bridge.cpp`

> Nếu bạn gặp lỗi liên quan `pch.h`/Precompiled Headers:
>
> - Cách nhanh nhất: trong project properties → **C/C++ → Precompiled Headers** → chọn **Not Using Precompiled Headers**  
> - Hoặc chỉ tắt cho riêng file: right click `sce_vivox_bridge.cpp` → Properties → C/C++ → Precompiled Headers → Not Using.

### 2.2. Cấu hình include & lib

Trong **Project Properties** (Configuration = `Release`, Platform = `x64`):

- **C/C++ → General → Additional Include Directories**:
  - Thêm đường dẫn:
    - `d:\SCEClient\vivox-sdk-5.27.1.33971.8937049b\SDK\include`
- **Linker → General → Additional Library Directories**:
  - Thêm:
    - `d:\SCEClient\vivox-sdk-5.27.1.33971.8937049b\SDK\lib`
- **Linker → Input → Additional Dependencies**:
  - Thêm (tùy SDK, thường là):
    - `vivoxsdk.lib`

### 2.3. Nội dung file `sce_vivox_bridge.cpp`

Bạn có thể dùng luôn file đã có sẵn trong repo:

- `d:\SCEClient\native\vivox\cpp-project\sce_vivox_bridge.cpp`

File này đã được chỉnh theo đúng API của SDK 5.27:

- `vx_initialize3(&cfg, sizeof(cfg))`
- `vx_get_message(vx_message_base_t**)`
- `vx_destroy_message(vx_message_base_t*)`
- `vx_sleep_milli_seconds(...)`
- `vx_req_account_anonymous_login_t` dùng `acct_name` (không phải `account_name`)

Nếu bạn không muốn copy/paste nữa thì chỉ cần **Add Existing Item** file này vào project DLL.

Nếu bạn vẫn muốn copy/paste, bạn có thể copy nội dung file trên vào `sce_vivox_bridge.cpp`.
Nó là bản rút gọn dựa trên sample `SimpleAPI\joinchannel\joinchannel.cpp`, chỉ giữ lại tối thiểu:

- khởi tạo SDK (`sce_vivox_init`)
- login ẩn danh (`sce_vivox_login`)
- join channel (`sce_vivox_join_channel`)
- mute/unmute (`sce_vivox_set_mute`)
- shutdown (`sce_vivox_shutdown`)

> **Lưu ý:** đoạn dưới chỉ là skeleton, có thể cần chỉnh thêm nếu SDK thay đổi.  
> Quan trọng là **pattern**: dùng `vx_req_*_create`, set field, gọi `vx_issue_request3`.

```cpp
// sce_vivox_bridge.cpp
#include <Vxc.h>
#include <VxcRequests.h>
#include <VxcResponses.h>

static VX_HANDLE g_connector = nullptr;
static VX_HANDLE g_account = nullptr;
static VX_HANDLE g_sessionGroup = nullptr;
static VX_HANDLE g_session = nullptr;

static void process_all_messages()
{
    vx_resp_base_t* resp = nullptr;
    int status = 0;
    while (vx_get_message(&resp, &status) == 0 && resp) {
        // TODO: nếu muốn log, bạn có thể printf ở đây.
        vx_free(resp);
        resp = nullptr;
    }
}

extern "C" {

__declspec(dllexport)
int sce_vivox_init(const char* acct_mgmt_server)
{
    vx_sdk_config_t cfg{};
    cfg.sdk_version = VIVOX_SDK_VERSION;
    cfg.path = nullptr;
    cfg.logging_level = 2; // INFO

    int rc = vx_initialize(&cfg);
    if (rc != 0) return rc;

    vx_req_connector_create_t* req = nullptr;
    rc = vx_req_connector_create_create(&req);
    if (rc != 0) return rc;

    req->acct_mgmt_server = vx_strdup(acct_mgmt_server);
    req->connector_handle = vx_strdup("sce_connector");
    req->log_level = 2;
    req->max_calls = 16;
    req->configured_codecs = vx_codec_opus_40_32;

    int count = 0;
    rc = vx_issue_request3(&req->base, &count);
    if (rc != 0) return rc;

    // Đợi response connector_create
    for (int i = 0; i < 50; ++i) {
        vx_resp_base_t* resp = nullptr;
        int status = 0;
        while (vx_get_message(&resp, &status) == 0 && resp) {
            if (resp->type == resp_connector_create) {
                if (resp->return_code == 0) {
                    auto* c = reinterpret_cast<vx_resp_connector_create_t*>(resp);
                    g_connector = c->connector_handle;
                    vx_free(resp);
                    return 0;
                } else {
                    int err = resp->status_code;
                    vx_free(resp);
                    return err;
                }
            }
            vx_free(resp);
        }
        vx_sleep(50);
    }
    return -1; // timeout
}

__declspec(dllexport)
int sce_vivox_login(const char* user_uri, const char* display_name, const char* access_token)
{
    if (!g_connector) return -1;

    vx_req_account_anonymous_login_t* req = nullptr;
    int rc = vx_req_account_anonymous_login_create(&req);
    if (rc != 0) return rc;

    req->connector_handle = g_connector;
    req->account_name = vx_strdup(user_uri);
    req->displayname = vx_strdup(display_name);
    req->access_token = vx_strdup(access_token);
    req->participant_property_frequency = 1;

    int count = 0;
    rc = vx_issue_request3(&req->base, &count);
    if (rc != 0) return rc;

    // Đợi resp_account_anonymous_login
    for (int i = 0; i < 50; ++i) {
        vx_resp_base_t* resp = nullptr;
        int status = 0;
        while (vx_get_message(&resp, &status) == 0 && resp) {
            if (resp->type == resp_account_anonymous_login) {
                if (resp->return_code == 0) {
                    auto* lr = reinterpret_cast<vx_resp_account_anonymous_login_t*>(resp);
                    g_account = lr->account_handle;
                    vx_free(resp);
                    return 0;
                } else {
                    int err = resp->status_code;
                    vx_free(resp);
                    return err;
                }
            }
            vx_free(resp);
        }
        vx_sleep(50);
    }
    return -1;
}

__declspec(dllexport)
int sce_vivox_join_channel(const char* channel_uri, const char* access_token)
{
    if (!g_connector || !g_account) return -1;

    // Tạo session group
    vx_req_sessiongroup_create_t* sg_req = nullptr;
    int rc = vx_req_sessiongroup_create_create(&sg_req);
    if (rc != 0) return rc;
    sg_req->account_handle = g_account;
    sg_req->sessiongroup_handle = vx_strdup("sce_sg");
    int count = 0;
    rc = vx_issue_request3(&sg_req->base, &count);
    if (rc != 0) return rc;

    // Tạo session (join channel)
    vx_req_sessiongroup_add_session_t* s_req = nullptr;
    rc = vx_req_sessiongroup_add_session_create(&s_req);
    if (rc != 0) return rc;
    s_req->sessiongroup_handle = vx_strdup("sce_sg");
    s_req->session_handle = vx_strdup("sce_session");
    s_req->uri = vx_strdup(channel_uri);
    s_req->connect_audio = 1;
    s_req->access_token = vx_strdup(access_token);

    rc = vx_issue_request3(&s_req->base, &count);
    if (rc != 0) return rc;

    g_sessionGroup = vx_strdup("sce_sg");
    g_session = vx_strdup("sce_session");
    return 0;
}

__declspec(dllexport)
int sce_vivox_set_mute(int muted)
{
    if (!g_connector) return -1;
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
    vx_uninitialize();
    g_connector = nullptr;
    g_account = nullptr;
    g_sessionGroup = nullptr;
    g_session = nullptr;
}

} // extern "C"
```

Build project ở cấu hình `Release | x64`.  
Kết quả: bạn sẽ có file DLL, ví dụ:

- `...\sce_vivox_bridge\x64\Release\sce_vivox_bridge.dll`

Copy file đó vào thư mục chạy game, gợi ý:

- `d:\SCEClient\run\SCEClient-1.8.9\`

---

## 3. Phần Java: JNA bridge

Tạo file Java mới trong SCEClient:

- Đường dẫn gợi ý:
  - `src/main/java/me/ethan/sceclient/voice/vivox/VivoxBridge.java`

Nội dung:

```java
package me.ethan.sceclient.voice.vivox;

import com.sun.jna.Library;
import com.sun.jna.Native;

public interface VivoxBridge extends Library {
    VivoxBridge INSTANCE = Native.load("sce_vivox_bridge", VivoxBridge.class);

    int sce_vivox_init(String acctMgmtServer);
    int sce_vivox_login(String userUri, String displayName, String accessToken);
    int sce_vivox_join_channel(String channelUri, String accessToken);
    int sce_vivox_set_mute(int muted);
    void sce_vivox_shutdown();
}
```

JNA sẽ tự tìm `sce_vivox_bridge.dll` trong:

- thư mục hiện tại (working dir),
- thư mục trong `PATH`,
- hoặc bạn có thể set `-Djava.library.path=` nếu cần.

Thực tế, chỉ cần bạn copy `sce_vivox_bridge.dll` vào `run/SCEClient-1.8.9/` (nơi Minecraft chạy) là thường đủ.

---

## 4. Sửa `VivoxManager` để dùng bridge

Trong file `VivoxManager.java`, thay logic hiện tại:

### 4.1. `init()`

Thay thân hàm bằng:

```java
public synchronized void init() {
    if (initialized) return;
    loadConfig();
    if (tokenGenerator == null || issuer == null || domain == null || domain.trim().isEmpty()) {
        Client.error("[Vivox] Cannot init: missing config");
        return;
    }

    String acctUrl = "https://" + domain + "/api2/";
    int rc = VivoxBridge.INSTANCE.sce_vivox_init(acctUrl);
    if (rc == 0) {
        initialized = true;
        Client.info("[Vivox] Initialized via native bridge.");
    } else {
        Client.error("[Vivox] Native init failed: " + rc);
    }
}
```

### 4.2. `login(String username)`

```java
public synchronized void login(String username) {
    if (!initialized || loggedIn || tokenGenerator == null) return;

    String userUri = String.format("sip:.%s.%s.@%s", issuer, username, domain);
    String token = tokenGenerator.generateLoginToken(username);

    int rc = VivoxBridge.INSTANCE.sce_vivox_login(userUri, username, token);
    if (rc == 0) {
        loggedIn = true;
        Client.info("[Vivox] Login OK via bridge.");
    } else {
        Client.error("[Vivox] Login failed via bridge: " + rc);
    }
}
```

### 4.3. `joinChannel(String roomHash)`

```java
public synchronized void joinChannel(String roomHash) {
    if (!initialized || !loggedIn || tokenGenerator == null) return;
    if (roomHash.equals(lastRoomHash)) return;

    String playerName = mc.getSession().getUsername();
    String channelUri = "sip:confctl-g-" + roomHash + "@" + domain;
    String token = tokenGenerator.generateJoinPositionalToken(playerName, roomHash);

    int rc = VivoxBridge.INSTANCE.sce_vivox_join_channel(channelUri, token);
    if (rc == 0) {
        this.currentSessionHandle = roomHash;
        this.lastRoomHash = roomHash;
        this.channelJoined = true;
        Client.info("[Vivox] Joined channel via bridge: " + roomHash);
    } else {
        Client.error("[Vivox] Join failed via bridge: " + rc);
    }
}
```

### 4.4. `setMuted(boolean muted)`

```java
public void setMuted(boolean muted) {
    if (!initialized) return;
    VivoxBridge.INSTANCE.sce_vivox_set_mute(muted ? 1 : 0);
}
```

### 4.5. `shutdown()`

```java
public void shutdown() {
    try {
        VivoxBridge.INSTANCE.sce_vivox_shutdown();
    } catch (Throwable ignored) {}
}
```

---

## 5. Quy trình tổng kết “chỉ việc nhét file”

1. **Copy SDK Vivox** vào `d:\SCEClient\vivox-sdk-5.27...` (khuyến nghị).
2. Trong Visual Studio:
  - Tạo project DLL `sce_vivox_bridge`.
  - Cấu hình include/lib như mục 2.2.
  - Dán code `sce_vivox_bridge.cpp` ở trên.
  - Build `Release | x64` → ra `sce_vivox_bridge.dll`.
3. Copy:
  - `sce_vivox_bridge.dll` → `d:\SCEClient\run\SCEClient-1.8.9\`
  - (và đảm bảo `vivoxsdk.dll` của SDK cũng nằm trong PATH hoặc cùng thư mục chạy).
4. Trong SCEClient:
  - Tạo file `VivoxBridge.java` như mục 3.
  - Sửa `VivoxManager` như mục 4.
5. Chạy lại:
  - `.\gradlew.bat compileJava`
  - `.\gradlew.bat runclient`
6. Test:
  - Bật module Proximity Voice.
  - Log phải cho thấy:
    - `Configuration loaded ...`
    - `Initialized via native bridge.`
    - Sau khi vào server: login/join OK, khi nhấn PTT thì người khác nghe được.

Nếu bạn gặp lỗi cụ thể ở bước nào (build DLL, lỗi link Vivox, lỗi load DLL trong Java, hay log Vivox trả mã khác 0), hãy gửi nguyên đoạn log/lỗi đó, mình sẽ chỉ tiếp đúng chỗ. 