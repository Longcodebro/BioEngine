# AGENTS.md — BioEngine Engineering Rules & Verification Harness

Tài liệu này khóa cứng toàn bộ quy chuẩn kiến trúc, toán học, công nghệ và cổng kiểm chứng cho dự án **BioEngine**. Mọi thay đổi mã nguồn PHẢI tuân thủ tuyệt đối các luật dưới đây.

---

## 1. Source of Truth (Chuẩn Toán học & Nghiệp vụ Tuyệt đối)
1. File công thức gốc [t_i_li_u_c_t_cho_ai_l_m_app_prd_tech_spec.md](t_i_li_u_c_t_cho_ai_l_m_app_prd_tech_spec.md) ở chế độ **CHỈ ĐỌC (READ-ONLY)** — tuyệt đối không xóa, không đổi tên, không sửa nội dung.
2. [docs/SPEC.md](docs/SPEC.md) là bản chuẩn hóa kỹ thuật 1-1 từ file gốc, bổ sung mô hình SQLite, các trường hợp biên và mục `Assumptions` cho các chi tiết UX/quyền Android chưa ghi tường minh.
3. **CẤM** tự ý đơn giản hóa công thức, đổi hằng số, thay đổi trọng số, thay đổi ngưỡng cảnh báo hay làm tròn trung gian làm sai lệch kết quả toán học.
4. **Phi chẩn đoán (Non-Diagnostic Copy):** Tuyệt đối không đưa ra chẩn đoán y khoa hay giọng điệu phán xét; mọi thông điệp UI phải diễn đạt theo hệ quả sinh học trực quan.

---

## 2. Tech Stack Cố định (Khớp Môi trường Linux Hiện tại)
- **Ngôn ngữ & UI:** Android Native — Kotlin + Jetpack Compose (Material 3) + Navigation Compose.
- **Lưu trữ cục bộ:** SQLite thuần qua interface `SqlDatabase` (100% local-first, không cloud).
- **Dependency Injection:** Manual DI qua `AppContainer` (không code-gen DI).
- **JDK & Android SDK:**
  - Môi trường chạy **JDK 21** (`/usr/bin/java`, OpenJDK 21), xuất bytecode **Java 17**.
  - **CẤM dùng `jvmToolchain(17)`** (gây tải/tìm toolchain không khớp JDK 21 trên máy).
  - Trong `:core`: cấu hình Kotlin `jvmTarget = JvmTarget.JVM_17` và `tasks.withType<JavaCompile> { options.release.set(17) }`.
  - Trong `:app`: cấu hình `compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }` và Kotlin `jvmTarget = JvmTarget.JVM_17` (không áp `options.release` đè bootclasspath Android nếu AGP báo xung đột, nhưng vẫn đảm bảo 100% bytecode Java 17).
  - `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`.
  - `local.properties` (bị ignore bởi git) phải chứa `sdk.dir=/home/long/Android/Sdk`.
- **Quản lý phiên bản:** Tập trung duy nhất tại `gradle/libs.versions.toml`.
- **THƯ VIỆN BỊ CẤM TUYỆT ĐỐI:** Room, KSP, kapt, Hilt, Dagger, các thư viện tối ưu hóa toán học ngoài (Module D tự cài Block Projected Coordinate Descent thuần Kotlin).
- **THƯ VIỆN ĐƯỢC PHÉP:**
  - Production: `kotlinx-serialization-json`, `kotlinx-coroutines-core`, `kotlinx-coroutines-android`, Jetpack Compose BOM + Material 3 + Material Icons Extended + Navigation Compose + Activity Compose + Core KTX + Lifecycle Runtime/ViewModel Compose.
  - Testing `:core`: `JUnit 5` (`junit-jupiter`, `junit-platform-launcher`), `org.xerial:sqlite-jdbc`.
  - Testing `:app`: `JUnit 4` (cho Robolectric/Compose UI test), `org.robolectric:robolectric`, `androidx.compose.ui:ui-test-junit4`, `androidx.compose.ui:ui-test-manifest`.

---

## 3. Ranh giới 2 Module Gradle Bắt buộc

### Module `:core` (Pure Kotlin/JVM)
- **LUẬT CỨNG:** **CẤM `import android.*`** hoặc bất kỳ lớp Android framework nào trong `:core`.
- **Chứa:**
  - Toàn bộ Entities, Input/Output DTOs, Enums và `UserState`.
  - Interface `SqlDatabase`, `SqlStatement`, `SqlCursor`, transaction helper (`BEGIN IMMEDIATE`, rollback trong `try/finally`), `JvmSqliteDatabase` (dùng trong test) và SQL Schema/Migrations (`SchemaV1`).
  - Toàn bộ 10 module logic `F01..F10` (tiền xử lý giấc ngủ, Bayes $S_{\text{base}}$, TPM, UMP, Caffeine $g_{PD}$, SRI/$\text{MSF}_{\text{sc}}$/SJL/$C_{\text{align}}$, bộ tối ưu ngủ bù 7 đêm & ngủ trưa, xếp lịch 24h & Leota RPE, vệ sinh số 3 kênh & DRS, bộ điều khiển JITAI, hàng rào an toàn, bộ điều phối pipeline ngày/tuần & backup JSON).
  - Các interface trừu tượng cho ngoại vi: `Clock`, `ScreenUsageProvider`, `AmbientLightProvider`, `NotificationScheduler`.
- **Kiểm thử:** Chạy 100% độc lập trên JVM với SQLite in-memory thật (`jdbc:sqlite::memory:`).

### Module `:app` (Android UI & System Adapters)
- **LUẬT CỨNG:** Tuyệt đối **KHÔNG** viết bất kỳ công thức toán học hay quy tắc tính chỉ số nào trong UI/Composable hoặc ViewModel. UI/ViewModel chỉ gọi UseCase/Coordinator trong `:core`.
- **Chứa:**
  - `AndroidSqlDatabase`: cài đặt `SqlDatabase` trên `SQLiteOpenHelper`, bắt buộc bật `WAL` (`enableWriteAheadLogging()` / `PRAGMA journal_mode=WAL`) và `PRAGMA foreign_keys = ON` trong `onConfigure`.
  - System Adapters:
    - `AndroidUsageStatsProvider` (`UsageStatsManager` để auto-prefill giờ tắt màn hình/mở khóa và đo thời lượng dùng app giải trí/mở khóa; luôn có fallback nhập tay khi chưa cấp quyền `PACKAGE_USAGE_STATS`).
    - `AndroidAmbientLightProvider` (`Sensor.TYPE_LIGHT` + độ sáng màn hình; luôn có fallback nhập tay khi không có cảm biến/chưa đo).
    - `AndroidNotificationScheduler` (`AlarmManager` / `NotificationManager` kèm kênh thông báo riêng cho Fixed Slots và JITAI; hoạt động an toàn khi chưa cấp `POST_NOTIFICATIONS` trên Android 13+).
  - `AppContainer` (Manual DI) khởi tạo DB, repository, adapters và `BioEngineCoordinator`.
  - ViewModel mỏng (`StateFlow`) và giao diện Jetpack Compose Material 3 gọn, nhanh (< 20s/ngày check-in), dùng `imePadding()` ở mọi form nhập liệu để bàn phím không che nút.

---

## 4. Bất biến An toàn Số học & Thời gian (Numerical & Time Invariants)
1. **Đơn vị & Mốc 00:00 nửa đêm:**
   - Mọi giờ trong ngày biểu diễn nhất quán ở phút từ nửa đêm $[0, 1440)$ (`Int`) hoặc giờ thực $[0.0, 24.0)$ (`Double`) kèm ngày logic `LocalDate` (chuẩn ISO `YYYY-MM-DD`).
   - Mọi phép trừ giờ vắt qua 00:00 bắt buộc dùng `mod24(x) = ((x % 24.0) + 24.0) % 24.0`, `mod1440(m)` và khoảng cách vòng $d_{\text{circ}}(a, b) = \min(|a - b|,\; 24 - |a - b|)$.
   - Tính trung bình giờ ngủ ($SO_w, SO_f$) bắt buộc dùng **trung bình vòng lượng giác** (`atan2(sum(sin), sum(cos))`), KHÔNG dùng trung bình cộng số học.
2. **Chặn `NaN`, `Infinity`, Chia cho 0:**
   - Mọi đầu vào số thực phải kiểm tra `isFinite()`.
   - Mọi mẫu số tiềm ẩn bằng 0 ($N - 1$, $T_{\text{sess}}$, $\mu_w$, $E_{\text{mel}}$) đều phải có chặn mẫu số theo đặc tả hoặc nhánh bảo vệ tường minh.
   - Mọi chỉ số đều phải clamp đúng miền giá trị ($S_{\text{base}} \in [6.5, 9.5]$, $\text{KSS} \in [1, 9]$, $\text{Alertness} \in [0, 100]$, $D_t \in [0, 15]$, $L \ge -54.67$, $x_{\text{sleep}}, C_{\text{align}}, x_{\text{exer}}, D_{\text{hyg}}, \text{DRS} \in [0, 100]$, $L_{\text{DW}} \in [35, 90]$, $B_{\text{DW}} \in [15, 25]$, $\text{RPE}_{\max} \in [5.0, 9.5]$).
3. **Cold Start & Missing Days:**
   - Ngày 0–13 chưa đủ dữ liệu lịch sử: gắn cờ `isLearningCircadian = true` (*"Đang học nhịp sinh học"*), sử dụng giá trị khởi tạo `UserState` an toàn, không crash hay sinh `NaN`.
   - Khi thiếu dữ liệu nhiều ngày (missing days): tuyệt đối không chia cho 0 trong SRI/MSF, cập nhật nợ ngủ & trạng thái UMP có kiểm soát theo `docs/SPEC.md`.
4. **Kiểm thử sai số (`epsilon`):**
   - Mọi test công thức toán phải chỉ rõ sai số `epsilon` (chặt hơn hoặc bằng sai số trong bảng Unit Test gốc).

---

## 5. Cổng Kiểm chứng Bắt buộc (Verification Gates)
- **Sau mọi thay đổi trong `:core`:**
  ```bash
  ./gradlew :core:test
  ```
  Phải đạt **100% PASS** (toàn bộ test mới + toàn bộ regression test các module trước).
- **Sau mọi thay đổi trong `:app`:**
  ```bash
  ./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
  ```
  Phải đạt **100% PASS**.
- **Luật cấm lách lỗi:**
  - CẤM xóa test, CẤM thêm `@Disabled` / `@Ignore`, CẤM nới lỏng `epsilon` hay sửa expected output để làm xanh test.
  - CẤM để lại `TODO()`, `NotImplementedError`, màn hình rỗng, nút bấm giả hoặc số liệu hardcode.

---

## 6. Lệnh Demo & Nghiệm thu trên Máy ảo `pocket_demo`
```bash
# Khởi động máy ảo có sẵn
$HOME/Android/Sdk/emulator/emulator -avd pocket_demo -gpu host -no-boot-anim &

# Chờ thiết bị boot hoàn tất
$HOME/Android/Sdk/platform-tools/adb wait-for-device
$HOME/Android/Sdk/platform-tools/adb shell getprop sys.boot_completed

# Cài APK debug
./gradlew :app:installDebug

# Mở ứng dụng & kiểm tra logcat không có FATAL EXCEPTION
$HOME/Android/Sdk/platform-tools/adb shell am start -n com.bioengine.app/.MainActivity
$HOME/Android/Sdk/platform-tools/adb logcat -d -s AndroidRuntime:E
```
