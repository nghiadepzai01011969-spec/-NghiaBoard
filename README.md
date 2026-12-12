# NghiaBoard v6 (Liquid Glass + Full Gboard Offline + Custom Icon)

Bàn phím Android tiếng Việt (Telex) phiên bản v6 tích hợp:
- **Hiệu ứng Liquid Glass (Kính lỏng)**:
  - Khúc xạ thấu kính phóng nhẹ ảnh nền / gradient ngay dưới từng phím.
  - Shader AGSL `RuntimeShader` (Android 13+) tạo viền kính bắt sáng, phản xạ cạnh Fresnel và loang sáng khi chạm; tự hạ về đa lớp kính mờ mượt mà trên Android 7–12.
  - 5 kiểu nền kính: *Ảnh nền / Aurora*, *Ocean Xanh*, *Sunset Hồng*, *Midnight Đen*, *Xuyên thấu mờ (Android 12+)*.
  - 3 mức độ trong kính + hiệu ứng **Spring Bounce** nảy phím đàn hồi khi gõ.
- **Biểu tượng ứng dụng tùy chỉnh** (Adaptive Icon + Legacy Icon sắc nét).
- **Giữ trọn bộ tính năng v5**: Chèn ảnh nền & chỉnh khung hiện, dán giả lập người gõ ngầm mượt xuống dòng, bộ nhớ tạm ghim + chọn nhiều phần, vuốt Space di chuyển con trỏ, vuốt Xóa theo từ + Hoàn tác, nhấn giữ gõ số/ký tự phụ, chế độ Một tay, Emoji & Kaomoji, Numpad 4x4, từ điển gõ tắt.

## Build APK trên GitHub
1. Giải nén file ZIP và đưa toàn bộ file trong `NghiaBoard_v6` lên repo GitHub mới.
2. Đảm bảo có file `.github/workflows/build-apk.yml`.
3. Vào tab **Actions**, đợi dấu tích xanh và tải **`NghiaBoard-v6-debug`**.
