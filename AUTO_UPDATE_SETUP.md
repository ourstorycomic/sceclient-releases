# Hướng dẫn Setup Auto Update cho SCE Client

## 🎯 Tổng quan
Hệ thống auto-update hỗ trợ cả private và public repository với nhiều phương án linh hoạt.

## 🔐 Giải pháp cho Private Repository

### Phương án 1: Tạo repo riêng cho releases (Khuyến nghị ⭐)
1. **Giữ nguyên repo chính là private** (source code an toàn)
2. **Tạo repo public riêng** chỉ để host file JAR:
   - Tên: `sceclient-releases` hoặc `sceclient-downloads`
   - Chọn **Public** 
   - **Chỉ chứa**: README, file JAR trong releases
   - **Không chứa**: Source code, config, secrets

### Phương án 2: Sử dụng GitHub Token
- Tạo Personal Access Token với quyền `public_repo`
- Embed token vào client (có rủi ro bảo mật)

### Phương án 3: Hosting riêng miễn phí
- Cloudflare R2 (10GB free)
- Firebase Storage (5GB free)  
- Netlify (100GB bandwidth/tháng)

## 📋 Setup cho Phương án 1 (Khuyến nghị)

### 1. Tạo Repository riêng cho releases
1. Tạo repo mới: `sceclient-releases`
2. Chọn **Public**
3. Chỉ dùng để host file JAR, không upload source code
4. Repo chính vẫn giữ private

### 2. Cập nhật thông tin trong code
Sửa file `src/main/java/me/ethan/sceclient/updater/UpdateChecker.java`:
```java
private static final String GITHUB_API = "https://api.github.com/repos/YOUR_GITHUB_USERNAME/sceclient-releases/releases/latest";
```
Thay `YOUR_GITHUB_USERNAME` bằng username GitHub của bạn.

### 3. Push code lên GitHub
```bash
git init
git add .
git commit -m "Initial commit with auto-update system"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/sceclient-releases.git
git push -u origin main
```

### 4. Tạo release đầu tiên
**Cách 1: Sử dụng script (Khuyến nghị)**
```bash
# Windows
.\release.bat 1.2.0

# Linux/Mac
./release.sh 1.2.0
```

**Cách 2: Thủ công**
```bash
# Cập nhật version trong build.gradle
# version = "1.2.0"

git add build.gradle
git commit -m "Bump version to 1.2.0"
git tag -a "v1.2.0" -m "Release version 1.2.0"
git push origin main
git push origin "v1.2.0"
```

### 5. Kiểm tra GitHub Actions
1. Vào repository trên GitHub
2. Click tab "Actions"
3. Xem quá trình build tự động
4. Sau khi hoàn tất, file JAR sẽ xuất hiện trong "Releases"

## 🔄 Cách hoạt động

### Client Side (Người dùng)
1. Khi khởi động Minecraft, client tự động kiểm tra update
2. Nếu có phiên bản mới, hiển thị thông báo
3. Người dùng chọn "Cập nhật" → tải file JAR mới
4. Khởi động lại Minecraft → client tự động thay thế file cũ

### Developer Side (Bạn)
1. Hoàn thành code mới
2. Chạy `release.bat 1.2.1` (hoặc version mới)
3. GitHub Actions tự động:
   - Build project
   - Tạo release
   - Upload file JAR
4. Tất cả người dùng sẽ nhận thông báo update

## 🛠️ Tùy chỉnh

### Thay đổi thông tin release
Sửa file `.github/workflows/release.yml` phần `body`:
```yaml
body: |
  ## Thay đổi trong phiên bản ${{ steps.get_version.outputs.VERSION }}
  
  - Tính năng mới của bạn
  - Sửa lỗi cụ thể
  - Cải thiện hiệu suất
```

### Thay đổi tần suất kiểm tra update
Trong `GuiMainMenu.java`, thêm timer để kiểm tra định kỳ:
```java
// Kiểm tra update mỗi 30 phút
if (System.currentTimeMillis() - lastUpdateCheck > 30 * 60 * 1000) {
    // Check for updates
}
```

## 🔒 Bảo mật
- Sử dụng HTTPS cho tất cả kết nối
- Không hardcode token vào code
- GitHub API public không cần authentication
- File JAR được verify bằng checksum (tùy chọn)

## 🚨 Lưu ý quan trọng
1. **Repository phải là PUBLIC** để API hoạt động không cần token
2. **Không upload source code** vào repo releases (chỉ dùng để host JAR)
3. **Version format**: Sử dụng semantic versioning (1.2.0, 1.2.1, etc.)
4. **Tag format**: Phải có prefix "v" (v1.2.0, v1.2.1, etc.)

## 🆘 Troubleshooting

### Lỗi "API rate limit exceeded"
- GitHub API có giới hạn 60 requests/hour cho IP
- Thêm delay giữa các lần check
- Sử dụng cache để giảm requests

### Update không hoạt động
1. Kiểm tra URL API trong UpdateChecker.java
2. Verify repository là public
3. Kiểm tra format tag (phải có "v" prefix)
4. Xem logs trong game console

### Build failed trên GitHub Actions
1. Kiểm tra Java version (phải là JDK 8)
2. Verify gradle wrapper có quyền execute
3. Kiểm tra dependencies trong build.gradle

## 📞 Hỗ trợ
Nếu gặp vấn đề, kiểm tra:
1. GitHub Actions logs
2. Game console logs
3. Network connectivity
4. Repository permissions