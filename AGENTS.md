# Quy ước làm việc với FixGo

Áp dụng cho toàn bộ dự án. FixGo là đồ án môn lập trình web Java theo **MVC truyền thống (Model 2)**. Viết code cơ bản, dễ đọc và có thể giải thích bằng kiến thức đã học.

## Giới hạn bắt buộc

- **Tuyệt đối cấm Spring, Spring Boot, Spring MVC, Spring Data và Spring Security.** Không thêm dependency, plugin, import, cấu hình hay annotation của Spring. Không tổ chức lại dự án theo kiến trúc Spring Boot, kể cả khi không cài Spring.
- Không dùng các annotation như `@SpringBootApplication`, `@Controller`, `@RestController`, `@RequestMapping`, `@GetMapping`, `@PostMapping`, `@Service`, `@Repository`, `@Component`, `@Autowired`, `@Bean` hay `@Transactional` của Spring.
- Không đưa framework Java khác vào dự án. Giữ Java 21, Jakarta Servlet 6, JSP, JSTL, EL, JPA/Hibernate, PostgreSQL và cách đóng gói WAR chạy trên Tomcat của nhóm.
- Dùng annotation chuẩn Servlet và JPA khi cần, như `@WebServlet`, `@WebFilter`, `@WebListener`, `@Entity`, `@Id`, `@Column` và `@OneToMany`. Dùng các gói `jakarta.servlet`, `jakarta.persistence` và `jakarta.mail` theo dự án khi chuyển ví dụ cũ trong sách sang FixGo.
- Chỉ làm đúng chức năng người dùng yêu cầu trong phạm vi môn học và đồ án. Không tự thêm tính năng, thư viện, công nghệ, tầng kiến trúc hoặc tái cấu trúc phần không liên quan. Nếu cần vượt phạm vi, giải thích lý do và **chờ người dùng cho phép trước khi thực hiện phần đó**.

## Giữ đúng quy mô đồ án môn học

- Áp dụng cho cả 5 thành viên. Chọn cách đơn giản nhất đáp ứng yêu cầu đã chốt, dễ đọc, dễ kiểm thử và dễ giải thích khi bảo vệ. Ưu tiên tận dụng code sẵn có và bỏ logic trùng trước khi thêm code.
- Không tự thêm lớp trung gian, cơ chế dự phòng, thử lại, lưu trạng thái hoặc tối ưu cho tải lớn chỉ vì hệ thống production thường có. Chỉ thêm khi có yêu cầu cụ thể hoặc lỗi đã xác định mà cách đơn giản hơn chưa giải quyết được.
- Khi rà code, phân biệt phần có thể rút gọn mà vẫn giữ nguyên hành vi với phần sẽ làm mất chức năng. Nếu code và tài liệu khác nhau, nêu rõ khác biệt để nhóm quyết định. Không tự cắt tính năng hay xóa hàm dùng chung khi chưa kiểm tra nơi gọi ở các nhánh liên quan, JSP/EL và các hàm do Servlet, JPA hoặc WebSocket gọi.
- Không đánh đổi tính đúng đắn để giảm số dòng. Giữ kiểm tra dữ liệu phía máy chủ, quyền trên từng dữ liệu, giao dịch và các bước ngăn nhận trùng đơn hoặc cộng tiền hai lần.

## Phân chia trách nhiệm trong MVC

| Thành phần | Cách triển khai |
| --- | --- |
| Servlet (`controller`) | Kế thừa `HttpServlet`. Nhận request trong `doGet` hoặc `doPost`, đọc tham số, kiểm tra dữ liệu phía máy chủ, gọi DAO hoặc Service. Đặt dữ liệu vào request rồi `forward` sang JSP, hoặc `sendRedirect` khi cần chuyển sang một yêu cầu mới. Không viết JPQL trong Servlet. |
| DAO (`model.dao`) | Truy cập cơ sở dữ liệu bằng JPA/Hibernate, quản lý vòng đời `EntityManager`, thực hiện truy vấn JPQL có tham số và các thao tác đọc, ghi. Đảm bảo giao dịch ghi được commit hoặc rollback và giải phóng tài nguyên đúng lúc. |
| Entity (`model.entity`) | Viết theo kiểu JavaBean với constructor không tham số, getter, setter và annotation JPA để ánh xạ dữ liệu, quan hệ giữa các đối tượng. |
| DTO (`model.dto`) | Chỉ tạo khi cần tổng hợp dữ liệu hoặc cần cấu trúc riêng cho một chức năng. Ví dụ, `CandidateDTO` tập hợp thông tin thợ, lịch, đánh giá và điểm điều phối. Không tạo cặp DTO đầu vào và đầu ra cho từng form theo thói quen. |
| Service (`service`) | Chỉ tạo lớp Java thuần khi nghiệp vụ phức tạp, cần tái sử dụng hoặc phối hợp nhiều thao tác. Giữ quy tắc nghiệp vụ độc lập với request, response và JSP. Không tạo Service chỉ để gọi lại một phương thức DAO. |
| JSP (`src/main/webapp`) | Hiển thị HTML bằng JSTL và EL. Dùng `<c:out>` cho văn bản do người dùng nhập. Không viết Java scriptlet, truy vấn cơ sở dữ liệu, gọi DAO hoặc xử lý nghiệp vụ trong JSP. |
| HttpSession | Lưu trạng thái đăng nhập trong thuộc tính `account` và trạng thái xác minh email. Kiểm tra mã và thời hạn ở máy chủ, xóa trạng thái xác minh sau khi hoàn tất. Dữ liệu chỉ dùng để hiển thị một lần thì ưu tiên request. |
| Filter | Để `AuthFilter` kiểm tra đăng nhập và vai trò chung theo URL. Trên đường dẫn đã được bảo vệ, Servlet dùng lại tài khoản đã xác thực, tránh truy vấn và kiểm tra lại cùng điều kiện. Vẫn kiểm tra quyền của từng thao tác, quyền sở hữu dữ liệu và các đường dẫn hoặc kết nối nằm ngoài phạm vi Filter. |
| Listener và tiện ích | Dùng Listener cho sự kiện vòng đời ứng dụng khi cần. Tận dụng các lớp sẵn có như `JpaUtil`, `PasswordUtil` và `MailUtil` đúng chức năng. |

### Cách chọn giải pháp đơn giản

- For a business operation that spans several DAOs, the service may own the transaction. In `DispatchService.acceptOrder()`, the service opens one `EntityManager`, passes it to each participating DAO, commits or rolls back, and closes it. DAOs run their queries and obtain their database locks using that manager.

- Trang liệt kê dịch vụ có thể đi thẳng theo luồng `ServiceServlet → ServiceCategoryDAO → ServiceServlet → services.jsp`.
- Khi thợ nhận đơn, `TechnicianOrderServlet` gọi `DispatchService` để xét điều kiện nhận đơn. `ScheduleService` phụ trách thời gian di chuyển và kiểm tra trùng lịch. Hai lớp này là Java thuần, không cần annotation hoặc cặp interface và implementation.
- Giao diện dùng HTML5, CSS3 và JavaScript thuần cho form, DOM, sự kiện, bộ đếm giờ và kiểm tra dữ liệu phía trình duyệt. Phần bản đồ dùng Leaflet và OpenStreetMap theo thiết kế của nhóm. Không tự chuyển sang SPA hoặc thay luồng Servlet/JSP bằng REST API.

## Phạm vi kiến thức đã đối chiếu

Đối chiếu yêu cầu với `README.md`, `docs/architecture.md`, `docs/diagram/HomeFix_Architecture_MVC.png`, bản phân công và báo cáo v7.4 trong `docs/`. Dùng tài liệu môn học để chọn cách triển khai. Việc sách có giới thiệu một kỹ thuật không đồng nghĩa với việc nhóm đã cho phép đưa kỹ thuật đó vào đồ án.

| Tài liệu | Phần sử dụng cho FixGo |
| --- | --- |
| Murach's Java Servlets and JSP, ấn bản 3 | Chương 2 về MVC Model 2. Các chương có slide của môn học được liệt kê bên dưới. |
| Slide chương 04–09 | HTML5/CSS3, Servlet, JSP và JavaBean, session và cookie, EL, JSTL. |
| Slide chương 12–15 | JDBC, JPA, JavaMail và kết nối SSL/TLS. FixGo dùng DAO với JPA/Hibernate và Jakarta Mail. |
| Slide chương 17–20 | Bảo mật ứng dụng web, HTTP request và response, Listener, Filter. |
| Murach's HTML5 and CSS3, ấn bản 3 | Cấu trúc HTML, CSS, bố cục, giao diện thích ứng, bảng, biểu mẫu và kiểm tra dữ liệu nhập. |
| Murach's JavaScript, ấn bản 2 | JavaScript cơ bản, hàm, đối tượng, DOM, sự kiện, kiểm tra dữ liệu và bộ đếm giờ. |

## Technical decisions and collaboration

### 1. Exercise independent judgment

- Evaluate proposals from the user and the agent by the same criteria. Point out weak assumptions, unnecessary complexity, and conflicts with the stated goal before recommending a design.
- When challenged, check the reasoning and evidence. If the recommendation still holds, explain why. If it changes, identify what was overlooked and how it affects the decision.
- Respect the user's final choice. Distinguish a project preference from a claim about correctness or performance.

### 2. Clarify decisions that change behavior

- Before a significant design change, restate the intended behavior in plain language. Separate confirmed requirements from assumptions. Check the current code, project documents, and earlier decisions for answers.
- If two plausible interpretations would change the outcome, data model, or another team member's work, explain the difference and ask a focused question. Wait for the answer before implementing the affected part. Continue independent work where possible.
- Handle routine implementation details independently. Do not reopen settled decisions unless new evidence reveals a conflict.

### 3. Review the design before committing to it

- Identify the problem and explain why a change is needed. Compare the proposal with the simplest viable alternative using the same criteria. Include the existing solution when it could meet the goal.
- Explain the benefits, costs, failure cases, and relevant edge cases. Identify affected classes, team members, tests, and report sections. Give a clear recommendation and its rationale.
- Check whether each proposed data structure, database table, or abstraction serves a concrete requirement. Explain how long temporary data must survive and what happens if it is lost.

### 4. Trace algorithms by hand before coding

- For a new algorithm or a change in behavior, walk through a realistic example and a boundary case. Show the inputs, intermediate values, state changes, and expected result. Use the same inputs when comparing alternatives.
- Check the result against the intended behavior before implementation. Distinguish a hand calculation from a test actually run against the code.

### 5. Match the requested scope

| User request | Expected work |
| --- | --- |
| Discussion | Analyze the idea, raise objections, and compare options. Leave files unchanged. |
| Design | Describe the rules, pseudocode, and worked examples. Edit documents only when requested. |
| Guidance | Explain the next steps and the reasoning so the student can write the code. |
| Scaffolding | Preserve the student's work. Provide method signatures and specific TODOs. Leave the requested exercises unsolved. |
| Implementation | Complete the requested behavior, verify it, and report remaining limitations. |
| Review | Report findings, evidence, impact, and suggested fixes. Leave files unchanged unless fixes are requested. |

When a request combines several tasks, apply the requested scope to each one separately. For example, a complete report and a Java skeleton can be delivered together.

### 6. Support the student's learning

- Prefer the simplest correct solution the student can understand, reproduce, test, and explain during a project defense. Stay within the course material and the traditional Servlet/JSP MVC rules above.
- Explain why each important step exists. When changing a method the student wrote, describe what changed, what stayed the same, and how to check the result.
