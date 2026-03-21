# Tóm tắt các sửa đổi

## 1. ThrowPreviewModule - Sửa vấn đề làm tối thanh công cụ

**File**: `src/main/java/me/ethan/sceclient/features/modules/ThrowPreviewModule.java`

**Vấn đề**: Sau khi bắn projectile, thanh công cụ (hotbar) bị tối

**Nguyên nhân**: GL states (blend, line smooth, line width) không được reset đúng cách sau khi render trajectory

**Giải pháp**: 
- Thêm `GlStateManager.disableBlend()` để tắt blend mode
- Thêm `GL11.glDisable(GL11.GL_LINE_SMOOTH)` để tắt line smoothing
- Reset `GL11.glLineWidth(1.0f)` về mặc định
- Reset blend function về mặc định

## 2. ItemPhysicsModule - Sửa vấn đề item tự động nhảy vào kho

**File**: `src/main/java/me/ethan/sceclient/mixins/common/entity/MixinEntityItem.java`

**Vấn đề**: Item tự động nhảy vào kho player khi đứng gần, ngay cả khi không shift

**Nguyên nhân**: Logic ban đầu cố gắng kiểm tra vận tốc item nhưng không chính xác

**Giải pháp**: 
- Đơn giản hóa logic: CHỈ cho phép pickup khi đang shift (sneaking)
- Loại bỏ logic kiểm tra vận tốc phức tạp

## 3. ItemPhysicsModule - Sửa vấn đề item teleport khi chuột phải

**File**: `src/main/java/me/ethan/sceclient/features/modules/ItemPhysicsModule.java`

**Vấn đề**: 
- Khi chuột phải vào item từ xa, item teleport đến dưới chân player
- Item không vào túi đồ
- Khi thả chuột hoặc di chuyển, item quay lại vị trí cũ

**Nguyên nhân**: Code cũ dùng `setPosition()` để teleport item trực tiếp

**Giải pháp**:
- Thay đổi từ teleport sang thêm motion (lực hút)
- Thêm logic hút liên tục khi giữ chuột phải
- Item sẽ bay về phía player một cách mượt mà
- Khi item chạm player (đang shift), nó sẽ được pickup vào túi

## 4. MusicManager - Sửa vấn đề queue nhạc không hoạt động

**File**: `src/main/java/me/ethan/sceclient/music/MusicManager.java`

**Vấn đề**: 
- Khi load playlist, chỉ có bài đầu tiên được phát
- Queue không có nhạc tiếp theo
- Sau khi hết bài đầu thì dừng hẳn

**Nguyên nhân**: 
- `playerManager.loadItem()` là async call
- Code gọi liên tiếp nhiều lần mà không đợi track trước load xong
- Các track sau không được queue đúng thứ tự

**Giải pháp**:
- Thêm `CountDownLatch` để đợi mỗi track load xong trước khi load track tiếp
- Timeout 5 giây cho mỗi track (đủ nhanh, không block lâu)
- Thêm logging chi tiết để debug
- Đảm bảo tracks được queue theo đúng thứ tự

## Cách test

1. **ThrowPreviewModule**: 
   - Bật module Throw Preview
   - Cầm bow/snowball/ender pearl
   - Bắn projectile
   - Kiểm tra thanh công cụ không bị tối

2. **Smart Pick**:
   - Bật Item Physics module với Smart Pick enabled
   - Đứng gần item → Item KHÔNG tự động vào túi
   - Giữ Shift và đứng gần item → Item vào túi
   - Chuột phải vào item từ xa → Item bay về phía bạn
   - Giữ Shift khi item chạm → Item vào túi

3. **Music Queue**:
   - Mở Music Player
   - Load một playlist YouTube (paste URL có list=...)
   - Kiểm tra "Up Next" section hiển thị các bài tiếp theo
   - Đợi bài đầu hết → Bài tiếp theo tự động phát
   - Kiểm tra console log để xem tracks được queue

## Build

```bash
./gradlew build --no-daemon
```

Build thành công! File JAR ở `build/libs/`
