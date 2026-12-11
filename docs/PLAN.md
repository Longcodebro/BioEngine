# BIOENGINE — KẾ HOẠCH TRIỂN KHAI & CỔNG KIỂM CHỨNG (`docs/PLAN.md`)

**Đối chiếu 1-1:** [docs/SPEC.md](SPEC.md) | **Luật kỹ thuật:** [AGENTS.md](../AGENTS.md) | **Nguồn gốc:** [t_i_li_u_c_t_cho_ai_l_m_app_prd_tech_spec.md](../t_i_li_u_c_t_cho_ai_l_m_app_prd_tech_spec.md)

Quy tắc đánh dấu: Chỉ tick `[x]` sau khi lệnh kiểm chứng `./gradlew ...` tương ứng đạt **100% PASS (exit code 0)** mà không bỏ qua hay nới lỏng bất kỳ test nào.

---

## PHASE 0: KHUNG GRADLE 2 MODULE & TẦNG SQLITE THUẦN

- [x] **P0.1 — Khởi tạo Gradle Wrapper, `settings.gradle.kts`, `gradle/libs.versions.toml`, `local.properties` và cấu hình 2 module `:core` & `:app`**
  - **Phạm vi file:** `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`, `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `local.properties`, `core/build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`.
  - **Ràng buộc:** JDK 21 xuất bytecode Java 17 (`jvmTarget = JVM_17`, `options.release = 17` cho `:core`, `compileOptions = VERSION_17` cho `:app`; KHÔNG dùng `jvmToolchain(17)`), `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`, KHÔNG Room/KSP/kapt/Hilt/Dagger, `chmod +x gradlew`.
  - **Kiểm chứng:** `./gradlew :core:tasks :app:tasks`

- [x] **P0.2 — Tầng SQLite thuần (`SqlDatabase`, `JvmSqliteDatabase`, `AndroidSqlDatabase`), Schema v1 & Transaction Helper (`BEGIN IMMEDIATE`)**
  - **Phạm vi file:**
    - `:core`: `core/src/main/kotlin/com/bioengine/core/db/SqlDatabase.kt`, `SchemaV1.kt`, `core/src/test/kotlin/com/bioengine/core/db/JvmSqliteDatabase.kt`, `SchemaV1Test.kt`.
    - `:app`: `app/src/main/kotlin/com/bioengine/app/db/AndroidSqlDatabase.kt`.
  - **Bảng Schema v1:** `user_state`, `daily_logs`, `exercise_logs`, `caffeine_logs`, `deep_work_sessions`, `evening_light_samples`, `daily_outputs`, `notification_events`, `app_settings`, `daily_state_snapshots`.
  - **Test bắt buộc:** `TC-P0-01` (khởi tạo 10 bảng & seed `user_state(id=1)` chuẩn Ngày 0), `TC-P0-02` (`PRAGMA foreign_keys = ON` chặn FK sai & cascade delete), `TC-P0-03` (`BEGIN IMMEDIATE` commit & rollback trong `try/finally`).
  - **Kiểm chứng:** `./gradlew :core:test`

---

## PHASE 1: TRIỂN KHAI LÕI `:core` THEO ĐÚNG THỨ TỰ `F01 → F10`

- [x] **P1.1 — `F01`: Thời gian Vòng tròn, Mốc Nửa đêm, An toàn Số học & `Clock`**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/math/CircularTime.kt`, `NumericSafety.kt`, `core/src/main/kotlin/com/bioengine/core/ports/Clock.kt`, `core/src/test/kotlin/com/bioengine/core/math/F01CircularTimeTest.kt`.
  - **Test bắt buộc:** `TC-F01-01` (**UT-01 phần $d_{\text{circ}}$**), `TC-F01-02`, `TC-F01-03`, `TC-F01-04`.
  - **Kiểm chứng:** `./gradlew :core:test`

- [x] **P1.2 — `F02`: Tiền xử lý Giấc ngủ & Hiệu chuẩn Bayes $S_{\text{base}}$ (Module A)**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/model/Models.kt`, `core/src/main/kotlin/com/bioengine/core/math/SleepPreprocessingEngine.kt`, `core/src/test/kotlin/com/bioengine/core/math/F02SleepPreprocessingTest.kt`.
  - **Test bắt buộc:** `TC-F02-01` (**UT-01 đầy đủ**), `TC-F02-02`, `TC-F02-03`, `TC-F02-04`.
  - **Kiểm chứng:** `./gradlew :core:test`

- [x] **P1.3 — `F03`: Động học Tỉnh táo 24h (TPM) & Nợ ngủ Đa ngày (UMP + Caffeine) (Module B)**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/math/AlertnessAndDebtEngine.kt`, `core/src/test/kotlin/com/bioengine/core/math/F03AlertnessAndDebtTest.kt`.
  - **Test bắt buộc:** `TC-F03-01` (**UT-06 phần b — `BIFURCATION`**), `TC-F03-02`, `TC-F03-03`, `TC-F03-04`, `TC-F03-05`.
  - **Kiểm chứng:** `./gradlew :core:test`

- [x] **P1.4 — `F04`: Nhịp sinh học & Độ đều đặn (`SRI`, $\text{MSF}_{\text{sc}}$, `SJL`, $C_{\text{align}}$) (Module C)**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/math/CircadianRegularityEngine.kt`, `core/src/test/kotlin/com/bioengine/core/math/F04CircadianRegularityTest.kt`.
  - **Test bắt buộc:** `TC-F04-01` (**UT-02 nguyên bản**), `TC-F04-02`, `TC-F04-03`, `TC-F04-04`.
  - **Kiểm chứng:** `./gradlew :core:test`

- [x] **P1.5 — `F05`: Tối ưu hóa Lịch Ngủ bù 7 đêm & Ngủ trưa Chiến lược (Module D)**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/math/RecoverySleepOptimizer.kt`, `core/src/test/kotlin/com/bioengine/core/math/F05RecoverySleepOptimizerTest.kt`.
  - **Test bắt buộc:** `TC-F05-01` (**UT-05 nguyên bản**), `TC-F05-02`, `TC-F05-03`, `TC-F05-04`.
  - **Kiểm chứng:** `./gradlew :core:test`

- [x] **P1.6 — `F06`: Xếp lịch 24h & Động học Vận động Session-RPE (Module E)**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/math/ScheduleAndExerciseEngine.kt`, `core/src/test/kotlin/com/bioengine/core/math/F06ScheduleAndExerciseTest.kt`.
  - **Test bắt buộc:** `TC-F06-01` (**UT-04 nguyên bản**), `TC-F06-02` (**UT-06 phần a**), `TC-F06-03`, `TC-F06-04`, `TC-F06-05`.
  - **Kiểm chứng:** `./gradlew :core:test`

- [x] **P1.7 — `F07`: Vệ sinh Số 3 Kênh & Chỉ số Sẵn sàng Không Bù trừ (`DRS`) (Module F)**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/math/DigitalHygieneAndDrsEngine.kt`, `core/src/test/kotlin/com/bioengine/core/math/F07DigitalHygieneAndDrsTest.kt`.
  - **Test bắt buộc:** `TC-F07-01` (**UT-03 nguyên bản**), `TC-F07-02`, `TC-F07-03`, `TC-F07-04`, `TC-F07-05`.
  - **Kiểm chứng:** `./gradlew :core:test`

- [x] **P1.8 — `F08`: Hệ thống Thông báo (`JITAI`) & Chống Mệt mỏi ($X_t$)**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/ports/SystemPorts.kt`, `core/src/main/kotlin/com/bioengine/core/engine/JitaiNotificationEngine.kt`, `core/src/test/kotlin/com/bioengine/core/engine/F08JitaiNotificationTest.kt`.
  - **Test bắt buộc:** `TC-F08-01`, `TC-F08-02`, `TC-F08-03`, `TC-F08-04`.
  - **Kiểm chứng:** `./gradlew :core:test`

- [x] **P1.9 — `F09`: Hàng rào An toàn & Tự kiểm tra Phi Chẩn đoán (`BIFURCATION`, `DATA_DETOX`, `CLINICAL_HINT`)**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/engine/SafetyGuardrailEngine.kt`, `ScreeningAssessments.kt`, `core/src/test/kotlin/com/bioengine/core/engine/F09SafetyGuardrailTest.kt`.
  - **Test bắt buộc:** `TC-F09-01`, `TC-F09-02`, `TC-F09-03`, `TC-F09-04`.
  - **Kiểm chứng:** `./gradlew :core:test`

- [x] **P1.10 — `F10`: Repository SQLite, Điều phối Pipeline Ngày/Tuần, Auto-Prefill & Backup JSON (`BioEngineCoordinator`)**
  - **Phạm vi file:** `core/src/main/kotlin/com/bioengine/core/db/BioEngineRepository.kt`, `core/src/main/kotlin/com/bioengine/core/engine/BioEngineCoordinator.kt`, `core/src/test/kotlin/com/bioengine/core/engine/F10BioEngineCoordinatorTest.kt`.
  - **Test bắt buộc:** `TC-F10-01`, `TC-F10-02`, `TC-F10-03`, `TC-F10-04`, `TC-F10-05`.
  - **Kiểm chứng:** `./gradlew :core:test`

---

## PHASE 2: GIAO DIỆN ANDROID (`:app`), SYSTEM ADAPTERS & UI STATE TESTS

- [x] **P2.1 — System Adapters, Manual DI (`AppContainer`), Material 3 Theme & Navigation Shell**
  - **Phạm vi file:** `app/src/main/kotlin/com/bioengine/app/adapters/AndroidClock.kt`, `AndroidUsageStatsProvider.kt`, `AndroidAmbientLightProvider.kt`, `AndroidNotificationScheduler.kt`, `BioEngineNotificationReceiver.kt`, `app/src/main/kotlin/com/bioengine/app/di/AppContainer.kt`, `app/src/main/kotlin/com/bioengine/app/BioEngineApplication.kt`, `app/src/main/kotlin/com/bioengine/app/ui/theme/Theme.kt`, `app/src/main/kotlin/com/bioengine/app/ui/BioEngineViewModel.kt`, `app/src/main/kotlin/com/bioengine/app/MainActivity.kt`.
  - **Yêu cầu:** Không công thức trong `:app`; mọi adapter quyền (`PACKAGE_USAGE_STATS`, `POST_NOTIFICATIONS`, `Sensor.TYPE_LIGHT`) tự rơi về chế độ nhập tay an toàn nếu chưa cấp quyền/không có cảm biến.
  - **Kiểm chứng:** `./gradlew :core:test :app:assembleDebug`

- [x] **P2.2 — Màn hình Dashboard (Tổng quan DRS, 4 Trụ cột, Đường cong Tỉnh táo 24h, 6 Khung giờ, Lịch Ngủ bù 7 đêm & Cờ An toàn)**
  - **Phạm vi file:** `app/src/main/kotlin/com/bioengine/app/ui/screens/DashboardScreen.kt`, `app/src/main/kotlin/com/bioengine/app/ui/components/AlertnessChart.kt`, `RecoveryPlanCard.kt`, `SafetyBannerCard.kt`.
  - **Yêu cầu:** Hiển thị nhãn *"Đang học nhịp sinh học"* trong 14 ngày đầu; tôn trọng `DATA_DETOX` (ẩn số DRS tuyệt đối); nút mở bảng tự kiểm tra ISI/ESS/STOP-Bang khi `CLINICAL_HINT` bật; biểu đồ Canvas 96 điểm trực quan; UX copy phi phán xét theo hệ quả sinh học.
  - **Kiểm chứng:** `./gradlew :core:test :app:assembleDebug`

- [x] **P2.3 — Màn hình Check-in Nhanh Buổi sáng (< 20s), Log Vận động, Caffeine & Vệ sinh Buổi tối**
  - **Phạm vi file:** `app/src/main/kotlin/com/bioengine/app/ui/screens/CheckInScreen.kt`, `ActivityLogScreen.kt`.
  - **Yêu cầu:** Auto-prefill giờ lên giường & thức dậy; 1 chạm `sol_min` (`10p / 25p / 45p` + tùy chỉnh), 1 chạm `kss_morning` (`1..9`), gạt `is_free_day`; nhập nhanh vận động (`duration`, `end_time`, `RPE 1..10`) hiển thị tức thì cảnh báo $\text{RPE}_{\max}$ & $B_{\min}$; nhập nhanh caffeine (1 chạm 60/100/200 mg); nhập tay/cảm biến ánh sáng buổi tối & giờ dùng app giải trí cuối cùng; dùng `imePadding()` tránh bàn phím che nút.
  - **Kiểm chứng:** `./gradlew :core:test :app:assembleDebug`

- [x] **P2.4 — Màn hình Phiên Deep Work (Bộ đếm giờ & Theo dõi Phân mảnh) + Xu hướng 14 ngày**
  - **Phạm vi file:** `app/src/main/kotlin/com/bioengine/app/ui/screens/DeepWorkScreen.kt`, `TrendsScreen.kt`.
  - **Yêu cầu:** Chọn loại `ANALYTICAL` / `CREATIVE`, tự gợi ý độ dài $L_{\text{DW}}$ và nghỉ $B_{\text{DW}}$, bộ đếm giờ thực + ghi nhận số lần mở khóa/chuyển app/xao nhãng (tự động hoặc nhập tay), tạm ngưng JITAI khi đang trong phiên; màn Xu hướng vẽ biểu đồ DRS, TST, Nợ ngủ $D_t$, SRI/SJL theo lịch sử 14 ngày.
  - **Kiểm chứng:** `./gradlew :core:test :app:assembleDebug`

- [x] **P2.5 — Màn hình Cài đặt, Quản lý Quyền, Bảng Tự kiểm tra (ISI/ESS/STOP-Bang) & Backup JSON**
  - **Phạm vi file:** `app/src/main/kotlin/com/bioengine/app/ui/screens/SettingsScreen.kt`, `ScreeningScreen.kt`.
  - **Yêu cầu:** Quản lý trạng thái quyền `UsageStats` & `Notifications` kèm nút mở cài đặt hệ thống và công tắc bật/tắt 3 lô cố định & JITAI; nút chạy hiệu chuẩn hàng tuần (`runWeeklyRecalibration`); xuất/nhập bản sao lưu JSON cục bộ; 3 bảng tự kiểm tra tham khảo ISI, ESS, STOP-Bang với tuyên bố phi chẩn đoán rõ ràng.
  - **Kiểm chứng:** `./gradlew :core:test :app:assembleDebug`

- [x] **P2.6 — Bộ UI State Tests (Robolectric + Compose UI Test) cho các Form & Luồng Trọng yếu**
  - **Phạm vi file:** `app/src/test/kotlin/com/bioengine/app/ui/BioEngineUiStateTest.kt`.
  - **Test bắt buộc:**
    - `TC-UI-01`: Form Check-in sáng < 20s (nhập `23:45`, `sol=25p`, `07:10`, `KSS=3`, lưu $\rightarrow$ Dashboard cập nhật `TST = 7.0h` và biểu đồ 96 điểm).
    - `TC-UI-02`: Form Vận động & Caffeine (log tập tối `RPE=9` + caffeine `100mg` $\rightarrow$ cập nhật trạng thái và tính lại trụ cột không crash).
    - `TC-UI-03`: Phiên Deep Work (khởi tạo/hoàn tất phiên `ANALYTICAL` ghi nhận `AFI` & `E_DW`).
    - `TC-UI-04`: Chế độ `DATA_DETOX` (ẩn điểm DRS số trên Dashboard) & màn Tự kiểm tra `CLINICAL_HINT` (chấm điểm ISI kèm khuyến cáo phi chẩn đoán).
    - `TC-UI-05`: Màn Cài đặt hoạt động an toàn khi chưa cấp quyền `UsageStats`/`Notifications` + Backup JSON hiển thị/khôi phục thành công.
  - **Kiểm chứng:** `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug`

---

## PHASE 3: NGHIỆM THU TỔNG & CHẠY THỬ TRÊN MÁY ẢO `pocket_demo`

- [x] **P3.1 — Kiểm thử Tổng & Build APK Debug Sạch**
  - **Kiểm chứng:** `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug` đạt 100% PASS, xác nhận tồn tại file `app/build/outputs/apk/debug/app-debug.apk`.

- [x] **P3.2 — Cài đặt & Chạy thử Thật trên Máy ảo `pocket_demo` (Manual Smoke Checklist)**
  - **Các bước bắt buộc:**
    1. Khởi động máy ảo `pocket_demo` (nếu chưa chạy) và chờ `sys.boot_completed=1`.
    2. Cài app qua `./gradlew :app:installDebug`.
    3. Mở app qua `$HOME/Android/Sdk/platform-tools/adb shell am start -n com.bioengine.app/.MainActivity`.
    4. Kiểm tra `adb logcat` xác nhận mở vào màn chính sạch sẽ, `FATAL EXCEPTION = 0`, thực hiện smoke check các tab chính (Dashboard / Check-in / Hoạt động / Deep Work / Xu hướng / Cài đặt) và giữ máy ảo mở sẵn cho người dùng demo.
