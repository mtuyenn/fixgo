# fixgo
Hệ thống điều phối và xếp lịch thợ sửa chữa các thiết bị gia đình

## Cần cài trước

- JDK 21 trở lên
- PostgreSQL (kèm pgAdmin)
- Tomcat 10.1

Không cần cài Maven, dự án đã có sẵn `mvnw.cmd`.

## Cài đặt lần đầu

1. Tải code về và chuyển sang nhánh `dev`:

```powershell
git clone https://github.com/mtuyenn/fixgo.git
cd fixgo
git switch dev
```

2. Mở pgAdmin, vào Query Tool, chạy **từng câu một**:

```sql
CREATE USER fixgo WITH PASSWORD 'fixgo123';
```

```sql
CREATE DATABASE fixgo OWNER fixgo;
```

Cả nhóm dùng chung tên và mật khẩu này trên máy cá nhân nên không cần sửa `persistence.xml`.

3. Chạy test:

```powershell
.\mvnw.cmd clean test
```

4. Chạy web bằng Tomcat. Lần chạy đầu, Hibernate tự tạo 18 bảng trong database `fixgo`.
Nếu web không chạy, kiểm tra PostgreSQL đã bật và đã làm bước 2 chưa.

Hồ sơ và đặt đơn dùng chung ArcGIS để tìm địa chỉ trong khu vực TP.HCM. Khi đặt đơn, nhấn Enter để tìm, kiểm tra vị trí rồi bấm trên bản đồ nếu cần chỉnh ghim.

## Làm việc với Git

- Không push thẳng lên `main`. Mỗi người tạo nhánh riêng từ `dev`:

| Thành viên | Nhánh |
|---|---|
| TV 1 | `feat/payment-wallet` |
| TV 2 | `feat/order-schedule` |
| TV 3 | `feat/dispatch` |
| TV 4 | `feat/auth-profile` |
| TV 5 | `feat/admin-review` |

```powershell
git switch -c feat/ten-nhanh
```

- Mỗi ngày trước khi code, lấy code mới của nhóm về nhánh mình:

```powershell
git fetch
git merge origin/dev
```

- Làm xong thì chạy lại test, push nhánh của mình và tạo Pull Request vào `dev`:

```powershell
git push -u origin feat/ten-nhanh
```

- Cần sửa Entity, DAO hoặc `pom.xml` thì báo nhóm trước.

Phân công chi tiết: `docs/FixGo_PhanCongCongViec_5ThanhVien_v7.4.docx`
