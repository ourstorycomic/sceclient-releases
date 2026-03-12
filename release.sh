#!/bin/bash

# Script để tạo release mới
# Sử dụng: ./release.sh 1.2.1

if [ -z "$1" ]; then
    echo "Cách sử dụng: ./release.sh <version>"
    echo "Ví dụ: ./release.sh 1.2.1"
    exit 1
fi

VERSION=$1
TAG="v$VERSION"

echo "🚀 Tạo release phiên bản $VERSION..."

# Kiểm tra git status
if [ -n "$(git status --porcelain)" ]; then
    echo "❌ Có thay đổi chưa commit. Vui lòng commit trước khi release."
    exit 1
fi

# Cập nhật version trong build.gradle
echo "📝 Cập nhật version trong build.gradle..."
sed -i "s/version = \".*\"/version = \"$VERSION\"/" build.gradle

# Commit thay đổi version
git add build.gradle
git commit -m "Bump version to $VERSION"

# Tạo và push tag
echo "🏷️  Tạo tag $TAG..."
git tag -a "$TAG" -m "Release version $VERSION"

echo "📤 Push changes và tag..."
git push origin main
git push origin "$TAG"

echo "✅ Release $VERSION đã được tạo!"
echo "🔗 Kiểm tra tại: https://github.com/YOUR_USERNAME/sceclient-releases/releases"
echo "⏳ GitHub Actions sẽ tự động build và upload file JAR..."