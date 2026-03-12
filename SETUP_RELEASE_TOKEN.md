# SETUP_RELEASE_TOKEN.md
# Hướng dẫn Setup RELEASE_TOKEN (làm 1 lần duy nhất)

## Tại sao cần RELEASE_TOKEN?

GitHub Actions chạy trong repo **private** (`SCEClient`), nhưng cần tạo release
trong repo **public** (`sceclient-releases`). `GITHUB_TOKEN` mặc định chỉ có
quyền trong repo hiện tại, nên cần một **Personal Access Token (PAT)** riêng có
quyền write vào repo public.

---

## Bước 1: Tạo Personal Access Token (PAT)

1. Truy cập: https://github.com/settings/tokens
2. Chọn **"Generate new token (classic)"**
3. Điền thông tin:
   - **Note:** `SCEClient Auto Release`
   - **Expiration:** No expiration (hoặc 1 năm)
4. Chọn scopes sau (chỉ cần tối thiểu):
   - ✅ `public_repo` — đủ để tạo release trên repo public
   - *(Nếu sau này cần release trên private repo thì chọn `repo` toàn phần)*
5. Click **"Generate token"**
6. **COPY TOKEN NGAY** — sẽ không xem lại được!

> Token có dạng: `ghp_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx`

---

## Bước 2: Thêm Token vào Repo Secrets

1. Mở: https://github.com/ourstorycomic/SCEClient/settings/secrets/actions
2. Click **"New repository secret"**
3. Điền:
   - **Name:** `RELEASE_TOKEN`  ← phải đúng tên này
   - **Secret:** Paste token vừa copy
4. Click **"Add secret"**

---

## Bước 3: Kiểm tra hoạt động

```powershell
# Test: Chạy thử workflow release thủ công (workflow_dispatch)
# Vào: https://github.com/ourstorycomic/SCEClient/actions
# Chọn workflow "Auto Release to Public Repo"
# Click "Run workflow" → nhập version
```

---

## Sử dụng sau khi setup xong

### Cách 1: Auto (khuyến nghị)
```bat
.\auto-release.bat 1.3.2
```
→ Tự động update version, commit, tag, push → GitHub Actions build + release

### Cách 2: Local (khi GitHub Actions bị lỗi)
```powershell
# Lần đầu: set token (lưu vĩnh viễn)
[System.Environment]::SetEnvironmentVariable("GITHUB_RELEASE_TOKEN","ghp_...", "User")

# Sau đó chỉ cần:
.\release-local.ps1 -Version 1.3.2
```
→ Build JAR trên máy bạn → upload thẳng lên GitHub API, không qua Actions

---

## Kiểm tra & Troubleshoot

| Vấn đề | Nguyên nhân | Giải pháp |
|--------|-------------|-----------|
| Actions chạy nhưng step "Create Release" fail 401 | RELEASE_TOKEN sai/hết hạn | Tạo token mới, cập nhật secret |
| Actions chạy nhưng step "Create Release" fail 403 | Token thiếu quyền `public_repo` | Tạo token lại, chọn đúng scope |
| Actions không tự chạy sau khi push tag | Workflow file không được commit | `git add .github/workflows/` rồi commit |
| Build fail: "ForgeGradle cannot download" | Mạng GitHub Actions bị chặn maven URL cũ | Đã fix HTTP→HTTPS trong build.gradle |
| Build timeout | Gradle không cache | Lần 2 sẽ nhanh hơn nhờ cache |

---

## Links nhanh

- Actions của repo private: https://github.com/ourstorycomic/SCEClient/actions
- Releases public:          https://github.com/ourstorycomic/sceclient-releases/releases
- Quản lý PAT tokens:       https://github.com/settings/tokens
