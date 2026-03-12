# Setup Private Repo với Public Releases

## 🎯 Mục tiêu
- **Source code**: Private (chỉ bạn thấy được)
- **Releases**: Public (mọi người download được)
- **Auto-update**: Hoạt động bình thường

## 📋 Các bước setup

### 1. Cấu hình Repository Settings
1. Vào: https://github.com/ourstorycomic/SCEClient/settings
2. Scroll xuống phần **"Danger Zone"**
3. **KHÔNG** click "Make public" (giữ repo private)

### 2. Public Releases (Quan trọng!)
GitHub **tự động public releases** ngay cả khi repo private. Không cần làm gì thêm!

### 3. Test Auto-Update
Sau khi có release, test bằng cách:

```java
// Chạy test này để kiểm tra API
java -cp "build/libs/*" TestUpdateCheck
```

## 🔍 Cách hoạt động

### Người dùng thấy gì:
- ✅ **Releases page**: https://github.com/ourstorycomic/SCEClient/releases
- ✅ **Download JAR**: Có thể tải về
- ❌ **Source code**: Không thấy được (404 error)
- ❌ **Issues/Wiki**: Không truy cập được

### GitHub API:
- ✅ **Releases API**: Public, không cần token
- ✅ **Download links**: Hoạt động bình thường
- ❌ **Repo content**: Private, cần token

## 🚀 Ưu điểm

1. **Đơn giản**: Chỉ 1 repo, không cần quản lý 2 repo
2. **Bảo mật**: Source code hoàn toàn private
3. **Tiện lợi**: Releases tự động public
4. **Auto-update**: Hoạt động như bình thường

## 🔧 Workflow hiện tại

1. **Developer** (bạn):
   ```bash
   # Tạo release mới
   ./release.bat 1.2.7
   ```

2. **GitHub Actions**:
   - Build JAR từ source private
   - Tạo public release
   - Upload JAR file

3. **Users**:
   - Thấy release tại: https://github.com/ourstorycomic/SCEClient/releases
   - Download JAR
   - Auto-update hoạt động

## ✅ Kết luận

Đây là giải pháp **tối ưu nhất**:
- Không cần tạo repo thứ 2
- Source code an toàn (private)
- Releases công khai (public)
- Auto-update hoạt động hoàn hảo