<div align="center">

# BioEngine

**Ứng dụng quản lý Giấc ngủ, Nhịp sinh học & Hiệu suất Cá nhân chạy 100% Local-First trên Android**

*Không cần đồng hồ thông minh · Nhập liệu < 20 giây/ngày · Không đám mây · Dựa trên mô hình khoa học thực chứng*

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-0F766E?style=flat-square&logo=android&logoColor=white)](https://github.com/Longcodebro/BioEngine/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21%20%7C%20Jetpack%20Compose-4351B8?style=flat-square&logo=kotlin&logoColor=white)](core/)
[![Storage](https://img.shields.io/badge/Storage-Pure%20SQLite%20(WAL)-147A5E?style=flat-square&logo=sqlite&logoColor=white)](core/src/main/kotlin/com/bioengine/core/db/SchemaV1.kt)
[![Tests](https://img.shields.io/badge/Tests-60%2F60%20Passing-D97724?style=flat-square)](docs/PLAN.md)
[![Release](https://img.shields.io/github/v/release/Longcodebro/BioEngine?style=flat-square&color=0F766E)](https://github.com/Longcodebro/BioEngine/releases/latest)

[Tải APK mới nhất](https://github.com/Longcodebro/BioEngine/releases/latest) · [Giao diện](#-giao-diện-ứng-dụng) · [Hướng dẫn sử dụng](#-hướng-dẫn-sử-dụng) · [Nền tảng khoa học](#-tính-năng--nền-tảng-khoa-học) · [Kiến trúc & Build](#-kiến-trúc--build-từ-mã-nguồn)

</div>

---

## Giới thiệu Sản phẩm

**BioEngine** giúp bạn đánh giá mức độ sẵn sàng hằng ngày, theo dõi nợ ngủ tích lũy, tối ưu lịch ngủ bù trong 7 đêm, sắp xếp khung giờ làm việc sâu (**Deep Work**) và vận động khớp với đồng hồ sinh học cá nhân — **hoàn toàn không cần đồng hồ thông minh (No-Wearable)** và **không gửi bất kỳ dữ liệu nào lên đám mây**.

Thay vì đo HRV hay SpO₂ liên tục, BioEngine kết hợp **check-in buổi sáng siêu nhanh (< 20 giây)** với **dữ liệu thụ động tùy chọn trên điện thoại** (`UsageStatsManager`, cảm biến ánh sáng môi trường) và đưa vào bộ máy mô phỏng toán học thuần Kotlin (6 module công thức + bộ điều khiển thông báo thông minh JITAI + hàng rào an toàn phi chẩn đoán).

### Điểm khác biệt cốt lõi
- **100% Local-First & Riêng tư tuyệt đối:** Toàn bộ dữ liệu nằm trong cơ sở dữ liệu SQLite cục bộ ngay trên thiết bị, hỗ trợ xuất/nhập bản sao lưu JSON bất cứ lúc nào.
- **Không phụ thuộc thiết bị đeo:** Hoạt động đầy đủ chỉ với điện thoại Android, kể cả khi chưa cấp quyền `UsageStats` hay thông báo nhờ chế độ nhập tay nhanh.
- **Chỉ số Sẵn sàng Không bù trừ (DRS):** Giấc ngủ là nền tảng — khi ngủ quá kém, cổng phi tuyến $G(x_{\text{sleep}})$ sẽ giữ điểm tổng ở mức thận trọng để bạn điều chỉnh cường độ làm việc/tập luyện thay vì cố ép.
- **Ngôn ngữ sinh học trực quan, không phán xét, không chẩn đoán y khoa:** Giao diện phong cách *Scandinavian Organic Wellness* tối giản, dễ đọc, chống mệt mỏi thông báo (alert fatigue) và chống ám ảnh điểm ngủ (`DATA_DETOX`).

---

## Giao diện Ứng dụng

Thiết kế đồng bộ trên **Stitch** theo bảng màu ngữ nghĩa dịu mắt (*Botanical Teal, Periwinkle Indigo, Warm Amber, Sage Emerald, Muted Coral*) trên nền trắng ấm `#F8F7F4`:

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/01_dashboard.png" width="200" alt="Tổng quan Dashboard" /><br />
      <b>1. Tổng quan</b><br />
      <sub>DRS, 4 trụ cột, Tỉnh táo 24h, Lịch hôm nay & Ngủ bù</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/02_sleep_checkin.png" width="200" alt="Check-in giấc ngủ" /><br />
      <b>2. Nhật ký — Giấc ngủ</b><br />
      <sub>Check-in sáng &lt; 20s, SOL 1 chạm, KSS 1–9</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/03_activity_evening.png" width="200" alt="Vận động, Caffeine & Buổi tối" /><br />
      <b>3. Nhật ký — Hoạt động</b><br />
      <sub>Session-RPE, Caffeine g_PD, Ánh sáng buổi tối</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/04_deep_work.png" width="200" alt="Phiên tập trung Deep Work" /><br />
      <b>4. Tập trung (Deep Work)</b><br />
      <sub>Hẹn giờ co giãn theo nợ ngủ & đo phân mảnh AFI</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/05_trends.png" width="200" alt="Xu hướng 14 ngày" /><br />
      <b>5. Xu hướng 14 ngày</b><br />
      <sub>Biểu đồ DRS, Giờ ngủ thực, Nợ ngủ & KPI nền</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/06_settings.png" width="200" alt="Cài đặt và sao lưu" /><br />
      <b>6. Cài đặt & Sao lưu</b><br />
      <sub>Quyền hệ thống, JITAI, Hiệu chuẩn tuần, File JSON</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/07_screening.png" width="200" alt="Bảng tự kiểm tra tham khảo" /><br />
      <b>7. Tự kiểm tra tham khảo</b><br />
      <sub>Thang ISI · ESS · STOP-Bang offline phi chẩn đoán</sub>
    </td>
  </tr>
</table>

---

## Cài đặt Nhanh & Dùng thử Dữ liệu Demo 14 ngày

### Bước 1: Tải file từ trang Release
Vào mục **[GitHub Releases (v1.1.0)](https://github.com/Longcodebro/BioEngine/releases/latest)** và tải về điện thoại Android (Android 8.0 trở lên):
1. **`BioEngine-v1.1.0.apk`** — File cài đặt ứng dụng tối ưu R8 (**1.4 MB**, đã ký APK Signature Scheme v2, cài đè trực tiếp lên `v1.0.0` không mất dữ liệu).
2. **`bioengine_demo_data.json`** *(tùy chọn)* — Bộ dữ liệu demo 14 ngày tính từ lõi toán học thật (có sẵn `demoShiftToToday: true`, tự khớp đúng ngày hiện tại của điện thoại).

### Bước 2: Cài đặt trên điện thoại Android
- **Cài trực tiếp trên máy:** Mở file `BioEngine-v1.1.0.apk` vừa tải → cho phép *"Cài đặt ứng dụng từ nguồn không xác định"* nếu được hỏi → bấm **Cài đặt**.
- **Hoặc cài qua cáp USB (ADB):**
  ```bash
  adb install -r BioEngine-v1.1.0.apk
  ```

### Bước 3: Nạp dữ liệu demo 14 ngày (tùy chọn — 3 chạm)
Nếu muốn xem ngay đầy đủ biểu đồ 14 ngày, đường cong caffeine, lịch ngủ bù 7 đêm và gợi ý ngủ trưa 20 phút:
1. Lưu file `bioengine_demo_data.json` vào thư mục **Download** trên điện thoại.
2. Mở **BioEngine** → tab **Cài đặt** → mục **Dữ liệu cục bộ (JSON)** → bấm **Chọn file JSON để nạp dữ liệu**.
3. Chọn `bioengine_demo_data.json` → quay lại **Tổng quan**, **Tập trung**, và **Xu hướng** để trải nghiệm ngay.
4. Khi muốn xóa dữ liệu demo để bắt đầu dùng thật từ Ngày 0, vào **Cài đặt → Xóa toàn bộ dữ liệu (về Ngày 0)**.

---

## Hướng dẫn Sử dụng

### 1. Quy trình hằng ngày (< 20 giây/ngày)

| Thời điểm | Màn hình | Thao tác nhanh |
| :--- | :--- | :--- |
| **Buổi sáng** (~10 giây) | **Nhật ký → Giấc ngủ** | Chọn **Hôm nay** (hoặc **Hôm qua** nếu quên ghi hôm trước) → chạm trực tiếp vào số giờ để mở **TimePicker** hoặc dùng nút `-30p/-5p/+5p/+30p` → chọn **Vào giấc** (`10p / 25p / 45p`) → chọn **Tỉnh táo lúc dậy** (`1–9`) → gạt **Ngày nghỉ không báo thức** hoặc **Thức > 20h liên tục** (nếu thức trắng) → **Lưu Check-in**. |
| **Đầu ngày** (xem nhanh) | **Tổng quan** | Kiểm tra điểm **Sẵn sàng (DRS)**, khung **Lịch hôm nay**, đường cong **Tỉnh táo 24h** (giờ Đỉnh & chú thích caffeine), giờ **Ngủ bù tối nay** và thẻ **Ngủ trưa** (nếu hiện). |
| **Khi làm việc sâu** | **Tập trung** | Chọn chế độ **Phân tích** (sáng) hoặc **Sáng tạo** (chiều) → bấm **Bắt đầu** theo độ dài khối gợi ý (`35–90p`). Đồng hồ chạy chuẩn theo giờ hệ thống (tự khôi phục dù khóa màn hình hay thoát app), nhắc nhở JITAI tự tạm ngưng. Xong bấm **Hoàn tất phiên** hoặc **Hủy**. |
| **Khi tập luyện / uống cà phê** | **Nhật ký → Hoạt động** | **Vận động:** Chọn thời lượng, giờ kết thúc, độ mệt **RPE 1–10** (nên giữ ≤ **Trần RPE**).<br>**Caffeine:** Chọn 1 chạm `Trà 60mg` / `Cà phê 100mg` / `Double 200mg` + giờ uống. |
| **Buổi tối** (trước khi ngủ) | **Nhật ký → Hoạt động → Ánh sáng & Buổi tối** | Chọn mức sáng phòng (`Tối 5lx` / `Ấm 30lx` / `Sáng 150lx`) hoặc bấm **Đo cảm biến** (hiển thị ngay `Hiện tại: XX lx`), kéo thanh độ sáng màn hình, bật/tắt **Lọc ánh sáng xanh** và **Giải trí sau giờ ngủ** → **Lưu buổi tối**. Khuyên bật **Giao diện → Tối** (*Warm Night Dark Mode*) trong **Cài đặt**. |
| **Tối Chủ nhật** (1 lần/tuần) | **Cài đặt → Hiệu chuẩn tuần** | Tự động chạy nền vào tối Chủ nhật (`≥ 20:00`) hoặc bấm **Chạy** thủ công để cập nhật kiểu thời sinh học ($\text{MSF}_{\text{sc}}$) và pha nhịp sinh học $p$ theo 14 ngày gần nhất. |

### 2. Ý nghĩa các Chỉ số & Biểu đồ chính
- **Nhãn `Đang học` → `Ổn định`:** Trong **14 ngày đầu**, app dùng mốc nền `8.0h` và hiệu chuẩn dần nhu cầu ngủ thật ($S_{\text{base}}$) bằng thuật toán Bayes vào những ngày nghỉ hoặc những sáng bạn dậy tỉnh táo ($\text{KSS} \le 3$). Đủ 14 ngày log, nhãn chuyển sang **`Ổn định`**.
- **Sẵn sàng (DRS 0–100) & 4 Trụ cột:**
  - **Giấc ngủ (35%):** Đánh giá ngủ thiếu cấp tính đêm qua, nợ ngủ tích lũy $D_t$ và tích lũy dài hạn UMP.
  - **Nhịp sinh học (25%):** Kết hợp độ đều đặn giấc ngủ (**SRI**) và độ lệch cuối tuần (**SJL**). Giữ giờ thức dậy ổn định giữa ngày thường và cuối tuần giúp điểm này cao.
  - **Vận động (20%):** Dựa trên tải buổi tập (`Thời lượng × RPE`), có tính phạt nếu tập quá nặng vượt trần $\text{RPE}_{\max}$ hoặc tập cường độ cao quá sát giờ ngủ (*Leota 2025*). Khi nợ ngủ cao ($\ge 4\text{h}$), ngày nghỉ tập không bị trừ nặng (`80` thay vì `65`).
  - **Vệ sinh số (20%):** Tổng hợp 3 kênh: phân mảnh chú ý khi làm việc sâu ($\text{AFI}_h$), ức chế melatonin do ánh sáng màn hình 3h trước ngủ ($M_{\text{supp}}$), và trì hoãn giờ ngủ do dùng app giải trí ($\text{BPI}_d$).
- **Đường cong Tỉnh táo 24h:** Đường nét liền màu xanh là tỉnh táo sinh học thuần túy (TPM); khi có log caffeine, đường nét đứt màu cam hiển thị phần tỉnh táo tăng thêm theo dược động học $g_{PD}$.
- **Ngủ bù tối nay (7 ngày):** Tối ưu hóa việc đi ngủ sớm hơn (tránh ngủ nướng quá nhiều làm lệch đồng hồ sinh học). Bấm nút **`7 ngày`** trên thẻ để xem chi tiết từng đêm.
- **Ngủ trưa chiến lược:** Tự xuất hiện khi nợ ngủ $D_t \ge 2.0\text{h}$ hoặc dự báo buồn ngủ đầu chiều cao ($\text{KSS} \ge 6.0$) — mặc định **20 phút** (hoặc **90 phút** chỉ khi nợ ngủ $\ge 5.0\text{h}$ vào ngày nghỉ).

### 3. Quyền Android, Thông báo & Hàng rào An toàn
- **Quyền tùy chọn (không bắt buộc):**
  - *Thống kê sử dụng (`PACKAGE_USAGE_STATS`):* Nếu bật trong **Cài đặt → Mở**, app tự điền gợi ý giờ ngủ/dậy từ lịch sử tắt màn hình & mở khóa. Nếu không bật, app dùng **Chế độ nhập tay dự phòng** hoàn toàn đầy đủ.
  - *Thông báo cục bộ (`POST_NOTIFICATIONS`):* Bật để nhận **3 mốc cố định** (Sáng +30p, Chiều +6h, Tối -90p) và tối đa **2 cảnh báo JITAI/ngày** có cơ chế chống làm phiền ($X_t > 2.5$ tự tạm ngưng).
- **Hàng rào An toàn Phi chẩn đoán:**
  - **Thiếu ngủ sâu (`BIFURCATION`):** Bật khi ngủ $< 3.8\text{h}$ hoặc thức liên tục $> 20.2\text{h}$.
  - **Thư giãn dữ liệu (`DATA_DETOX`):** Tự ẩn điểm DRS số tuyệt đối khi mở xem điểm ngủ $> 5$ lần/ngày kết hợp khó ngủ (`sol >= 45p`) kéo dài $> 14$ ngày.
  - **Gợi ý Tự kiểm tra (`CLINICAL_HINT`):** Mở nhanh 3 thang tự chấm điểm tham khảo offline **ISI / ESS / STOP-Bang** khi khó vào giấc kéo dài 3 tuần hoặc ngủ đủ $\ge 7.5\text{h}$ suốt 14 ngày nhưng sáng vẫn rất buồn ngủ ($\text{KSS} \ge 7$).

### 4. Sao lưu & Chuyển máy
Vào **Cài đặt → Sao lưu cục bộ (JSON)**:
- Bấm **Lưu file sao lưu vào máy** để lưu bản `.json` đầy đủ 100% lịch sử.
- Khi đổi máy, cài lại APK và bấm **Chọn file JSON để nạp dữ liệu** để khôi phục nguyên vẹn.

---

## Tính năng & Nền tảng Khoa học

| Module lõi | Phạm vi | Cơ sở khoa học |
| :--- | :--- | :--- |
| **F01–F02 (Module A)** | Xử lý thời gian vòng 24h qua mốc 00:00 & hiệu chuẩn Bayes $S_{\text{base}} \in [6.5, 9.5]\text{h}$ | Tiền xử lý độ trễ vào giấc SOL & Bayes Chuẩn–Chuẩn |
| **F03 (Module B)** | Đường cong tỉnh táo 96 mốc (TPM), nợ ngủ dị cân bằng (UMP), caffeine $g_{PD}$, cờ `BIFURCATION` | Borbély / Ingre (2014), Subramaniyan (2025) |
| **F04 (Module C)** | Chỉ số đều đặn giấc ngủ `SRI`, kiểu thời sinh học $\text{MSF}_{\text{sc}}$, lệch pha `SJL` & $C_{\text{align}}$ | Phillips et al. (*Scientific Reports*, 2017) |
| **F05 (Module D)** | Tối ưu lịch ngủ bù 7 đêm (Block Projected Coordinate Descent thuần Kotlin) & ngủ trưa 20p/90p | Kitamura et al. (*Scientific Reports*, 2016) |
| **F06 (Module E)** | Xếp lịch 6 khung 24h, co giãn Deep Work ($L_{\text{DW}}, B_{\text{DW}}$), trần $\text{RPE}_{\max}$ & phạt tập tối $\Delta\text{SOL}$ | Gabriel & Zierath (2019), Leota et al. (2025), Vallat et al. (2022) |
| **F07 (Module F)** | Vệ sinh số 3 kênh ($\text{AFI}_h, E_{\text{DW}}, E_{\text{mel}}, M_{\text{supp}}, \text{BPI}_d$) & DRS không bù trừ $\text{WAMPI}^- \times G(x_{\text{sleep}})$ | Orben & Przybylski (*Nature Human Behaviour*, 2019), Krause et al. (2017) |
| **F08–F10** | 3 lô thông báo cố định + JITAI ($X_t$), `DATA_DETOX`, `CLINICAL_HINT`, SQLite ACID & Backup JSON | Thiết kế chống alert fatigue & orthosomnia |

---

## Kiến trúc & Build từ Mã nguồn

Dự án chia chặt thành **2 Gradle Module** (xem chi tiết luật kiến trúc tại [AGENTS.md](AGENTS.md)):
- **`:core`** (Pure Kotlin/JVM — **0 `import android.*`**): Toàn bộ công thức toán `F01–F10`, interface `SqlDatabase`, Schema SQLite v1 (10 bảng), `BioEngineCoordinator`, và **51 Unit Test** JUnit 5 chạy trên SQLite in-memory thật (`org.xerial:sqlite-jdbc`).
- **`:app`** (Android Native — Kotlin + Jetpack Compose Material 3 + Navigation Compose): `AndroidSqlDatabase` (`SQLiteOpenHelper` bật `WAL` + `PRAGMA foreign_keys = ON`), Manual DI qua `AppContainer` (không Room/Hilt/Dagger/KSP), các Adapter hệ thống có fallback nhập tay (`JobScheduler`, `BOOT_COMPLETED`, cảm biến ánh sáng bất đồng bộ), Warm Night Dark Mode, R8 minification (`1.4 MB`), và **9 Compose UI / Adapter Tests** trên Robolectric API 34.

### Yêu cầu môi trường & Lệnh kiểm chứng
- **JDK:** OpenJDK 21 (xuất bytecode Java 17)
- **Android SDK:** `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35` (khai báo `sdk.dir` trong `local.properties`)

```bash
# 1. Chạy toàn bộ 51 Unit Tests lõi JVM (bao gồm 6/6 UT gốc + SQLite in-memory)
./gradlew :core:test

# 2. Chạy toàn bộ 60 kiểm thử (Core + Robolectric Compose UI Tests) và build APK debug + R8 release
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease

# 3. Cài đặt bản R8 tối ưu lên thiết bị thật hoặc máy ảo Android
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## Tài liệu Dự án
- **Đặc tả công thức gốc (Chỉ đọc — Source of Truth):** [t_i_li_u_c_t_cho_ai_l_m_app_prd_tech_spec.md](t_i_li_u_c_t_cho_ai_l_m_app_prd_tech_spec.md)
- **Quy chuẩn Kỹ thuật & Kiến trúc:** [AGENTS.md](AGENTS.md)
- **Đặc tả Chuẩn hóa & Bộ Test Case (`F01–F10`):** [docs/SPEC.md](docs/SPEC.md)
- **Kế hoạch Triển khai & Kiểm chứng (`20/20` hoàn tất):** [docs/PLAN.md](docs/PLAN.md)

---

> **Lưu ý Phi Chẩn đoán:** BioEngine là công cụ tự theo dõi giấc ngủ, nhịp sinh học và hiệu suất cá nhân mang tính tham khảo, **không phải thiết bị y tế và không thay thế chẩn đoán hay tư vấn của bác sĩ chuyên khoa**.
