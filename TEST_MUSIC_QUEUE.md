# Hướng dẫn test Music Queue - CẬP NHẬT

## Vấn đề đã phát hiện:

YouTube Mix/Radio playlists (URL có `list=RD...`) không thể enumerate được bằng yt-dlp với `--flat-playlist`.

## Các thay đổi mới:

1. **YtDlpHelper**: 
   - Thử `--print url` trước (lấy full URLs)
   - Nếu thất bại, fallback về `--print id`
   - Thêm `--playlist-end` để giới hạn số lượng

2. **MusicManager**: 
   - Thêm logging chi tiết hơn
   - Cảnh báo khi playlist enumeration thất bại

## Cách test:

### Test 1: Playlist thường (không phải Mix/Radio)

Thử với playlist thường của YouTube:
```
https://www.youtube.com/playlist?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf
```

Hoặc bất kỳ playlist nào KHÔNG bắt đầu bằng `RD`

**Kết quả mong đợi**:
```
[YtDlpHelper] Output line: https://www.youtube.com/watch?v=...
[YtDlpHelper] Exit code: 0, found X URLs.
[MusicManager] Playlist enumeration found X tracks
[MusicManager] Loading first track: ...
[MusicManager] First track loaded, queue size: 1
[MusicManager] Starting background loader for remaining X tracks...
```

### Test 2: YouTube Mix (list=RD...)

URL bạn đã test:
```
https://www.youtube.com/playlist?list=RDj2ua5ZbfMfk
```

**Vấn đề**: YouTube Mix là dynamic playlist, yt-dlp không enumerate được

**Giải pháp tạm thời**: Dùng playlist thường thay vì Mix

### Test 3: Single video

Paste một URL video đơn lẻ:
```
https://www.youtube.com/watch?v=dQw4w9WgXcQ
```

**Kết quả mong đợi**: Load 1 bài duy nhất

## Lưu ý quan trọng:

### YouTube Mix/Radio playlists KHÔNG hoạt động

Các URL có dạng:
- `list=RDxxxxxx` (Radio/Mix)
- `list=RDCMxxxxxx` (Channel Mix)
- `list=RDMMxxxxxx` (Music Mix)

Đây là dynamic playlists do YouTube tạo tự động, không có danh sách cố định.

### Giải pháp:

1. **Dùng playlist thường**: Tạo playlist riêng trên YouTube và dùng URL đó
2. **Dùng ytsearch**: Thay vì playlist, search nhiều bài:
   ```
   ytsearch10:tên bài hát
   ```
   Sẽ tìm 10 kết quả đầu tiên

## Test lại với playlist thường:

Hãy thử với một playlist thường (không phải Mix) và gửi log cho tôi:

1. Tìm một playlist YouTube thường (URL có `list=PL...` hoặc `list=UU...`)
2. Load vào Music Player
3. Gửi console log

## Log cần xem:

```
[YtDlpHelper] Output line: ...
[YtDlpHelper] Exit code: ...
[MusicManager] Playlist enumeration found X tracks
[MusicManager] queue size: ...
```

Nếu vẫn thấy `found 0 URLs`, gửi toàn bộ log cho tôi.
