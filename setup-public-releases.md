# Giải pháp: Repository riêng cho Releases

## Vấn đề hiện tại
- Repository `ourstorycomic/SCEClient` là private
- GitHub token không có quyền truy cập private repo
- Cần giữ mã nguồn private nhưng cho phép auto-update public

## Giải pháp
Tạo repository public riêng chỉ để chứa releases:

### Bước 1: Tạo repository public mới
1. Vào GitHub → New Repository
2. Tên: `sceclient-releases` 
3. Chọn **Public**
4. Không cần README, .gitignore

### Bước 2: Cập nhật UpdateChecker
Thay đổi API URL từ:
```java
private static final String GITHUB_API = "https://api.github.com/repos/ourstorycomic/SCEClient/releases/latest";
```

Thành:
```java
private static final String GITHUB_API = "https://api.github.com/repos/ourstorycomic/sceclient-releases/releases/latest";
```

### Bước 3: Tạo GitHub Actions cho releases repo
File `.github/workflows/release.yml` trong repo `sceclient-releases`:

```yaml
name: Auto Release
on:
  repository_dispatch:
    types: [new-release]
  workflow_dispatch:
    inputs:
      version:
        description: 'Version to release'
        required: true
      download_url:
        description: 'JAR download URL'
        required: true

jobs:
  create-release:
    runs-on: ubuntu-latest
    steps:
    - name: Create Release
      uses: softprops/action-gh-release@v1
      with:
        tag_name: v${{ github.event.inputs.version }}
        name: SCE Client ${{ github.event.inputs.version }}
        body: |
          ## SCE Client ${{ github.event.inputs.version }}
          
          ### 🚀 Tính năng mới:
          - Cải thiện hiệu suất
          - Sửa lỗi và tối ưu hóa
          
          ### 📦 Cách cài đặt:
          1. Tải file JAR bên dưới
          2. Thay thế file cũ
          3. Khởi động lại Minecraft
        files: ${{ github.event.inputs.download_url }}
```

### Bước 4: Script tự động
Tạo script để tự động tạo release trong repo public:

```bash
# release-public.bat
@echo off
set VERSION=%1
echo Creating public release for version %VERSION%...

# Upload JAR file và tạo release trong repo public
# (cần implement)
```

## Ưu điểm
- ✅ Mã nguồn vẫn private
- ✅ Releases public cho auto-update  
- ✅ Không cần GitHub token với quyền cao
- ✅ Kiểm soát được những gì public

## Nhược điểm
- ❌ Cần quản lý 2 repositories
- ❌ Process phức tạp hơn một chút

Bạn có muốn thực hiện giải pháp này không?