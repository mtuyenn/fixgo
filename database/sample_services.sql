-- Chạy một lần trên database mới, khi category_id tự tăng từ 1.
-- image_name là tên file trong thư mục webapp/images.
INSERT INTO service_categories (category_name, description, image_name) VALUES
    ('Điện lạnh', 'Vệ sinh máy lạnh, kiểm tra và nạp gas khi máy làm mát yếu. Sửa tủ lạnh không đủ lạnh hoặc bị đóng tuyết.', 'dien-lanh.jpg'),
    ('Điện dân dụng', 'Lắp đèn, thay ổ cắm và công tắc bị hỏng. Tìm và xử lý chỗ chập điện khi nhà bị mất điện cục bộ.', 'dien-dan-dung.jpg'),
    ('Nước', 'Thay vòi nước bị rò rỉ, thông đường ống khi bồn rửa hoặc sàn nhà tắm thoát nước chậm.', 'nuoc.jpg'),
    ('Đồ gia dụng', 'Vệ sinh lồng máy giặt để loại bỏ cặn bẩn và mùi hôi. Kiểm tra, sửa máy nước nóng khi nước không đủ ấm.', 'do-gia-dung.jpg'),
    ('Khoan và lắp đặt', 'Khoan tường, lắp kệ và treo tivi tại nhà. Thợ đo vị trí, căn thẳng và cố định giá đỡ theo loại tường.', 'tho-khoan.jpg');

-- Đơn giá tính bằng đồng, thời lượng tính bằng phút.
INSERT INTO services (category_id, service_name, unit_price, estimated_duration) VALUES
    -- Điện lạnh
    (1, 'Vệ sinh máy lạnh', 150000, 60),
    (1, 'Nạp gas máy lạnh', 200000, 45),
    (1, 'Sửa tủ lạnh', 250000, 90),

    -- Điện dân dụng
    (2, 'Thay ổ cắm, công tắc', 80000, 30),
    (2, 'Lắp đèn', 100000, 45),
    (2, 'Dò và sửa chập điện', 250000, 90),

    -- Nước
    (3, 'Thay vòi nước', 100000, 30),
    (3, 'Thông nghẹt', 200000, 60),

    -- Đồ gia dụng
    (4, 'Vệ sinh máy giặt', 120000, 60),
    (4, 'Sửa máy nước nóng', 180000, 60),

    -- Khoan và lắp đặt
    (5, 'Lắp kệ treo tường', 100000, 30),
    (5, 'Lắp giá treo tivi', 180000, 60);
