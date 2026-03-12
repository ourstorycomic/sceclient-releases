# Hướng dẫn Setup Hosting miễn phí cho Auto Update

## 🎯 So sánh các phương án

| Phương án | Ưu điểm | Nhược điểm | Phù hợp |
|-----------|---------|------------|---------|
| **Repo riêng (Public)** | ✅ Miễn phí vĩnh viễn<br>✅ Không cần token<br>✅ Tự động CI/CD | ❌ Cần tạo repo mới | ⭐ Khuyến nghị |
| **GitHub Token** | ✅ Dùng repo hiện tại<br>✅ Tự động CI/CD | ❌ Token có thể bị hack<br>❌ Phức tạp hơn | 🔶 Tạm được |
| **Cloudflare R2** | ✅ 10GB miễn phí<br>✅ Không giới hạn bandwidth<br>✅ CDN toàn cầu | ❌ Cần setup thủ công | 🔶 Tốt cho scale lớn |
| **Firebase Storage** | ✅ 5GB miễn phí<br>✅ Dễ setup | ❌ Có giới hạn bandwidth | 🔶 Đơn giản |

## 🏆 Phương án khuyến nghị: Repo riêng

### Bước 1: Tạo repo public riêng
```bash
# Tạo repo mới trên GitHub: sceclient-releases (Public)
# Chỉ dùng để host JAR files, không chứa source code
```

### Bước 2: Setup GitHub Actions tự động
Tạo file `.github/workflows/deploy-to-releases.yml` trong repo chính (private):

```yaml
name: Deploy to Releases Repo

on:
  push:
    tags:
      - 'v*'

jobs:
  deploy:
    runs-on: ubuntu-latest
    steps:
    - uses: actions/checkout@v3
    
    - name: Setup JDK 8
      uses: actions/setup-java@v3
      with:
        java-version: '8'
        distribution: 'temurin'
        
    - name: Build JAR
      run: ./gradlew clean jar
      
    - name: Deploy to releases repo
      env:
        RELEASES_TOKEN: ${{ secrets.RELEASES_REPO_TOKEN }}
      run: |
        # Script tự động push JAR tới repo releases
        VERSION=${GITHUB_REF#refs/tags/v}
        
        # Clone releases repo
        git clone https://$RELEASES_TOKEN@github.com/YOUR_USERNAME/sceclient-releases.git releases
        cd releases
        
        # Copy JAR file
        cp ../build/libs/*.jar ./SCEClient-$VERSION.jar
        
        # Create release
        gh release create v$VERSION ./SCEClient-$VERSION.jar \
          --title "SCE Client $VERSION" \
          --notes "Auto-generated release"
```

### Bước 3: Tạo Personal Access Token
1. Vào GitHub Settings → Developer settings → Personal access tokens
2. Tạo token mới với quyền `public_repo`
3. Thêm vào Secrets của repo chính: `RELEASES_REPO_TOKEN`

## 🔧 Phương án Cloudflare R2 (Nâng cao)

### Setup Cloudflare R2
1. Đăng ký Cloudflare (miễn phí)
2. Tạo R2 bucket: `sceclient-updates`
3. Tạo custom domain: `updates.yourdomain.com`

### Upload script
```bash
# upload-release.sh
#!/bin/bash
VERSION=$1
JAR_FILE="build/libs/SCEClient-$VERSION.jar"

# Upload JAR
aws s3 cp $JAR_FILE s3://sceclient-updates/releases/SCEClient-$VERSION.jar \
  --endpoint-url https://your-account-id.r2.cloudflarestorage.com

# Update version.json
cat > version.json << EOF
{
  "version": "$VERSION",
  "filename": "SCEClient-$VERSION.jar",
  "changelog": "Release $VERSION",
  "release_date": "$(date -I)"
}
EOF

aws s3 cp version.json s3://sceclient-updates/ \
  --endpoint-url https://your-account-id.r2.cloudflarestorage.com
```

## 🚀 Phương án Firebase (Đơn giản)

### Setup Firebase
1. Tạo project Firebase
2. Enable Storage
3. Cấu hình rules:
```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /sceclient/{allPaths=**} {
      allow read: if true;  // Public read
      allow write: if false; // Only admin write
    }
  }
}
```

### Upload script
```javascript
// upload-firebase.js
const admin = require('firebase-admin');
const fs = require('fs');

admin.initializeApp({
  credential: admin.credential.cert('service-account-key.json'),
  storageBucket: 'your-project.appspot.com'
});

async function uploadRelease(version, jarPath) {
  const bucket = admin.storage().bucket();
  
  // Upload JAR
  await bucket.upload(jarPath, {
    destination: `sceclient/releases/SCEClient-${version}.jar`,
    public: true
  });
  
  // Update version info
  const versionInfo = {
    version: version,
    filename: `SCEClient-${version}.jar`,
    changelog: `Release ${version}`,
    release_date: new Date().toISOString()
  };
  
  const file = bucket.file('sceclient/version.json');
  await file.save(JSON.stringify(versionInfo), {
    metadata: { contentType: 'application/json' },
    public: true
  });
}
```

## 📝 Kết luận

**Khuyến nghị cho bạn:**
1. **Tạo repo public riêng** - Đơn giản, miễn phí, tự động
2. Giữ repo chính private để bảo vệ source code
3. Chỉ public file JAR trong releases

**Lý do:**
- ✅ Hoàn toàn miễn phí và vĩnh viễn
- ✅ Không cần token (tránh rủi ro bảo mật)
- ✅ Tự động CI/CD với GitHub Actions
- ✅ Professional và đáng tin cậy
- ✅ Dễ quản lý và maintain

Bạn muốn tôi hướng dẫn chi tiết phương án nào?