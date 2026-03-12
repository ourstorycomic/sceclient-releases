# 🤖 Setup Auto-Release System

## ✅ Đã hoàn thành:
- Auto-update system hoạt động
- Repository public `sceclient-releases` sẵn sàng
- GitHub Actions workflow đã cập nhật

## 🔧 Setup cuối cùng (1 lần duy nhất):

### Bước 1: Tạo GitHub Token cho Cross-Repo Release
1. Vào GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic)
2. Click "Generate new token (classic)"
3. Đặt tên: `SCEClient Cross Repo Release`
4. Chọn scopes:
   - ✅ `public_repo` (để tạo release trong repo public)
5. Click "Generate token"
6. **Copy token** (chỉ hiển thị 1 lần)

### Bước 2: Thêm Token vào Repository Secrets
1. Vào repo private: https://github.com/ourstorycomic/SCEClient/settings/secrets/actions
2. Click "New repository secret"
3. Name: `RELEASE_TOKEN`
4. Value: [paste token vừa tạo]
5. Click "Add secret"

## 🚀 Cách sử dụng Auto-Release:

### Tạo release mới (tự động):
```bash
.\auto-release.bat 1.3.1
```

Script sẽ tự động:
1. ✅ Cập nhật version trong build.gradle
2. ✅ Cập nhật version trong UpdateChecker.java  
3. ✅ Commit changes
4. ✅ Tạo tag v1.3.1
5. ✅ Push lên GitHub
6. ✅ Kích hoạt GitHub Actions
7. ✅ GitHub Actions sẽ:
   - Build JAR từ repo private
   - Tạo release trong repo public
   - Upload JAR file
   - Client tự động nhận update

### Kiểm tra:
- **Actions**: https://github.com/ourstorycomic/SCEClient/actions
- **Releases**: https://github.com/ourstorycomic/sceclient-releases/releases

## 🎯 Kết quả cuối cùng:
- ✅ **1 lệnh** → release hoàn chỉnh
- ✅ **Mã nguồn private** (SCEClient repo)
- ✅ **Releases public** (sceclient-releases repo)  
- ✅ **Auto-update** hoạt động tự động
- ✅ **Không cần thao tác thủ công**

Sau khi setup token, chỉ cần chạy `.\auto-release.bat [version]` là xong!