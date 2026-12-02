# Tài liệu 5 chức năng bổ sung

Thư mục này ghi lại 5 chức năng được bổ sung cho hệ thống DryFood, cùng phần khảo
sát ban đầu và báo cáo tổng kết.

| # | Chức năng | Tài liệu | Commit |
|---|---|---|---|
| — | Khảo sát code hiện trạng | [`00_survey.md`](00_survey.md) | — |
| — | Nền tảng dùng chung | [`01_nen_tang.md`](01_nen_tang.md) | `eb3abab` |
| 1 | Khách tự hủy đơn | [`01_huy_don.md`](01_huy_don.md) | `5d01227` |
| 2 | Chính sách đổi trả khi thanh toán | [`02_doi_tra.md`](02_doi_tra.md) | `04b25d4` |
| 3 | Theo dõi đơn trên bản đồ | [`03_theo_doi_don.md`](03_theo_doi_don.md) | `f04eea6` |
| 4 | Thanh toán QR chuyển khoản | [`04_thanh_toan_qr.md`](04_thanh_toan_qr.md) | `ef5668c` |
| 5 | Voucher đề xuất theo hạng | [`05_voucher.md`](05_voucher.md) | `36bcb65` |
| — | Báo cáo tổng kết + giá trị cần duyệt | [`BAO_CAO.md`](BAO_CAO.md) | — |

## Đọc theo thứ tự nào

Muốn hiểu nhanh toàn bộ: đọc `BAO_CAO.md` trước (nó liệt kê mọi giá trị mặc định
cần duyệt), rồi mở tài liệu của chức năng quan tâm.

Muốn xem nền tảng kỹ thuật dùng chung (lịch sử trạng thái có người thực hiện, kiểu
tiền, mã lỗi 403/409) thì đọc `01_nen_tang.md` trước các tài liệu chức năng.

## Quy ước

- Số đầu tên file là số chức năng trong đề bài, không phải thứ tự làm. Thứ tự làm
  thực tế: nền tảng → 2 → 5 → 4 → 1 → 3 (chức năng sau dùng lại hạ tầng của chức
  năng trước).
- Mỗi chức năng một commit cục bộ riêng, đúng như yêu cầu. Chưa `git push` — việc
  đẩy code là của chủ dự án.
