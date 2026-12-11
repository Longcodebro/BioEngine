# BIOENGINE — ĐẶC TẢ KỸ THUẬT & TOÁN HỌC CHUẨN HÓA (`docs/SPEC.md`)

**Nguồn chân lý gốc (Read-Only):** [t_i_li_u_c_t_cho_ai_l_m_app_prd_tech_spec.md](../t_i_li_u_c_t_cho_ai_l_m_app_prd_tech_spec.md)  
**Kiến trúc:** Local-first Android Native (2 Gradle modules: `:core` Pure Kotlin/JVM + `:app` Jetpack Compose Material 3 + SQLite thuần).

---

## PHẦN 1: NGUYÊN TẮC NỀN TẢNG, BẤT BIẾN TOÀN HỆ THỐNG & GIẢ ĐỊNH

### 1.1 Quy ước Thời gian & Xử lý Mốc 00:00 Nửa đêm
1. **Định danh Ngày Logic (`date_iso: String`, định dạng `YYYY-MM-DD`):**
   - Mỗi bản ghi giấc ngủ gắn với **ngày thức dậy** (sáng hôm đó người dùng check-in). Ví dụ: lên giường lúc `23:45` ngày `2026-12-10`, thức dậy `07:10` ngày `2026-12-11` $\rightarrow$ thuộc `date_iso = "2026-12-11"`.
2. **Biểu diễn Thời điểm trong ngày:**
   - Trong DB và Form nhập liệu: số phút nguyên kể từ `00:00` (`Int` $\in [0, 1439]$), ví dụ `23:45 = 1425`, `00:10 = 10`, `07:10 = 430`.
   - Trong tính toán toán học: giờ thực (`Double` $\in [0.0, 24.0)$), quy đổi `hours = minutes / 60.0`.
3. **Phép toán Vòng tròn 24 giờ (bắt buộc không trả về số âm):**
   - $\text{mod}_{24}(x) = ((x \bmod 24) + 24) \bmod 24 \in [0, 24)$
   - $\text{mod}_{1440}(m) = ((m \bmod 1440) + 1440) \bmod 1440 \in [0, 1440)$
   - Khoảng cách vòng: $d_{\text{circ}}(a, b) = \min(|a - b|,\; 24 - |a - b|) \in [0, 12]$ (giả định $a, b \in [0, 24)$ đã chuẩn hóa qua $\text{mod}_{24}$).
   - **Trung bình vòng cho giờ bắt đầu ngủ ($SO_w, SO_f$):** Khi gom nhiều đêm ngủ vắt qua nửa đêm (ví dụ `23:30` và `00:30`), dùng trung bình lượng giác:
     $$\bar{\theta} = \text{atan2}\!\left(\sum_{i} \sin\!\left(\frac{2\pi h_i}{24}\right),\; \sum_{i} \cos\!\left(\frac{2\pi h_i}{24}\right)\right), \qquad \bar{h} = \text{mod}_{24}\!\left(\frac{24\,\bar{\theta}}{2\pi}\right)$$
4. **Đơn vị thời gian chặt chẽ theo từng công thức:**
   - `TST`, $S_{\text{base}}$, $D_t$, $\Delta t$ (UMP & Leota), $B_{\min}$, $a_k$, $w_k$, $\text{MSF}_{\text{sc}}$, $\text{SJL}$, $T_{\text{wake}}$, $T_{\text{bed}}$: **giờ (hours)**.
   - `sol_min`, $\Delta\text{SOL}$, $L_{\text{DW}}$, $B_{\text{DW}}$, $T_{\text{sess}}$, $T_{\text{dist}}$, $\Delta t_m$, `ex_duration_min`, `BPI_d` ($t_{\text{last\_leisure}} - t_{\text{bed,target}}$), thời lượng ngủ trưa (`nap_plan`): **phút (minutes)**.
   - `ump_S`, `ump_L`, $U = 497$, $L_{\min} = -54.67$: **mili-giây (ms)** (PVT metric).
   - `ed50_mel = 14.0`, $E_{\text{mel}}$, $E_{\text{amb}}$: **melanopic lux / lux**.

### 1.2 Xử lý Khởi động Lạnh (Cold Start — Ngày 0..13)
- Khởi tạo `UserState` đúng hằng số nguồn (Mục 4B file gốc):
  - `s_base_mu = 8.0` (h), `s_base_var = 0.5625` ($0.75^2$), `n_cal = 0`, `sum_tst_cal = 0.0`
  - `msf_sc = 3.5` (`03:30`), `circadian_phase_p = 16.8` (h)
  - `ump_S = 176.0` (ms), `ump_L = 140.0` (ms), `debt_eff = 0.0` (h)
  - `ed50_mel = 14.0` (mlux), `notif_fatigue_X = 0.0`
- Trong 14 ngày đầu (`totalLoggedDays < 14`): gắn cờ `isLearningCircadian = true`, hiển thị nhãn *"Đang học nhịp sinh học"* trên UI.
- Khi có $< 2$ ngày log giấc ngủ (chưa tính được $\text{SRI}$ do mẫu $N - 1 = 0$): giữ $\text{SRI}_{\text{fallback}} = 85.0$, $\text{SJL} = 0.0$, $C_{\text{align}} = 85.0$ (trung tính lành mạnh để không phạt oan ngày đầu sử dụng và tránh chia cho 0).
- Khi trong cửa sổ 7/14 ngày chưa có đủ cả ngày làm việc (`is_free_day == false`) và ngày nghỉ (`is_free_day == true`): vẫn tính $\text{SRI}$ bình thường nếu $N \ge 2$; giữ nguyên `UserState.msf_sc`, đặt $\text{SJL} = 0.0$.

### 1.3 Xử lý Thiếu Dữ liệu Nhiều ngày (Missing Days)
- **Trong Module B (UMP & $D_t$):** Nếu khoảng cách giữa ngày log gần nhất và ngày hiện tại là $g$ ngày bị bỏ sót ($g = \text{daysBetween} - 1 > 0$), giả lập $g$ ngày trung lập (ngủ đủ $S_{\text{base}}$ giờ và thức $24 - S_{\text{base}}$ giờ mỗi ngày bị thiếu) để:
  - $D$ phân rã tự nhiên theo $D \leftarrow 0.85\,D$ cho mỗi ngày thiếu (vì $S_{\text{base}} - S_{\text{base}} = 0$).
  - `ump_S`, `ump_L` và `tpm_S` tiến dần ổn định mà không đóng băng giả hay bùng nổ `NaN`.
- **Trong Module C (SRI):** Chỉ tính các cặp ngày liên tiếp thật sự có dữ liệu $(d, d+1)$ trong cửa sổ $N \in \{7, 14\}$ ngày gần nhất; gọi số cặp hợp lệ là $N_{\text{pairs}}$. Nếu $N_{\text{pairs}} > 0$, mẫu số là $M \cdot N_{\text{pairs}}$ (khi đủ $N$ ngày liên tục thì $N_{\text{pairs}} = N - 1$, khớp 100% công thức gốc). Nếu $N_{\text{pairs}} = 0$, dùng fallback cold start.
- **Trong Module F (Vệ sinh số):** Nếu trong ngày chưa có phiên Deep Work nào thì $\overline{\text{AFI}}_{\text{work}} = 0.0$; nếu chưa có mẫu ánh sáng buổi tối thì $\overline{M}_{\text{supp,3h}} = 0.0$; nếu không dùng app giải trí sau `t_bed_target` thì $\text{BPI}_d = 0.0$.

### 1.4 An toàn Số học (Floating-Point & Boundary Invariants)
- Mọi kết quả đầu ra số thực bắt buộc `isFinite() == true` (tuyệt đối không `NaN`, không `±Infinity`).
- Mọi phép chia có mẫu khả dĩ bằng 0 được bảo vệ theo đúng công thức nguồn (`max(E_mel, 1e-3)`, `max(mu_w, 1e-6)`) hoặc nhánh kiểm tra $N_{\text{pairs}} == 0$, $T_{\text{sess}} \le 0$.
- Mọi đầu vào từ người dùng/cảm biến được validate & sanitize trước khi tính (`sol_min >= 0`, `kss_morning in 1..9`, `ex_rpe in 1..10`, `ex_duration_min >= 0`, `caf_mg >= 0`, `scr_brightness in 0.0..1.0`, `ambient_lux >= 0.0`, `unlock_cnt/switch_cnt/reopen_cnt >= 0`).

### 1.5 Nguyên tắc Trải nghiệm (< 20 giây/ngày) & Phi Chẩn đoán
- Check-in sáng hỗ trợ auto-prefill giờ lên giường/dậy từ `ScreenUsageProvider` (nếu có quyền) hoặc giờ thói quen $(T_{\text{bed}}, T_{\text{wake}})$, chọn 1 chạm `sol_min` (`10p / 25p / 45p` hoặc tùy chỉnh), 1 chạm `kss_morning` (`1..9`), 1 gạt `is_free_day`.
- Mọi thông điệp hiển thị diễn đạt theo **hệ quả sinh học trực quan**, không phán xét, tuyệt đối không chẩn đoán y khoa.

### 1.6 Giả định Kỹ thuật Đã Chốt (`Assumptions` — Tối giản, An toàn, Local-first)
Các chi tiết phụ chưa nêu tường minh trong file công thức gốc được chốt cố định như sau:
1. **A1 — Mốc chuyển ngày logic:** Giấc ngủ được gắn với `LocalDate` của thời điểm thức dậy (`t_wake`). Nửa đêm `00:00` xử lý qua `mod24`/`mod1440` và `d_circ`.
2. **A2 — Trạng thái đầu `tpm_S` (Ingre 2014) ngày 0:** File gốc khởi tạo `ump_S = 176.0`, `ump_L = 140.0` (đơn vị ms cho UMP), không ghi riêng $S_w$ ban đầu của TPM (đơn vị KSS-homeostat $[2.4, 14.3]$). Khởi tạo `tpm_S = 13.82` (trạng thái cân bằng 8h ngủ / 16h thức của mô hình Ingre 2014) và cập nhật nối tiếp sau mỗi đêm/ngày.
3. **A3 — Ảnh hưởng Caffeine ($g_{PD}$) lên đường cong Tỉnh táo:** Giữ nguyên công thức $g_{PD}(t, c)$ của Module B. Khi có nhiều liều trong ngày, hệ số tổng $G_{PD}(t) = \prod_i g_{PD}(t, c_i) \in (0, 1]$ (với $g_{PD} = 1.0$ khi $t < t_{0,i}$). Trên `alertness_curve[96]`, luôn tính `kssRaw(t)` và `alertnessRaw(t)` nguyên bản theo Ingre 2014, đồng thời tính `kssEffective(t) = clip(1.0 + (kssRaw(t) - 1.0) * G_PD(t), 1.0, 9.0)` và `alertnessEffective(t) = 100 * (9 - kssEffective(t)) / 8` (khi không có caffeine, $G_{PD}(t) = 1 \Rightarrow \text{Effective} \equiv \text{Raw}$).
4. **A4 — Bước cập nhật mệt mỏi thông báo JITAI ($X_t = 0.95 X_{t-1} + \mathbb{I}_{E_t}$):** Áp dụng suy giảm $0.95$ **mỗi giờ trôi qua** giữa 2 lần đánh giá (tức $X_{\text{decayed}} = X_{\text{prev}} \cdot 0.95^{\Delta h}$, tương đương $X_t = 0.95 X_{t-1} + \mathbb{I}_{E_t}$ ở bước chuẩn 1 giờ; ở 1 bước rời rạc $\Delta h = 1$ khớp chính xác 100% phương trình gốc). Khi gửi 1 cảnh báo JITAI ($\mathbb{I}_{E_t} = 1$), cộng thêm $1.0$. Điều này đảm bảo ngưỡng tạm ngưng $X_t > 2.5$ vận hành thực tế (không khóa cứng cả tuần sau 2 thông báo).
5. **A5 — Quyền Android & Phương án Nhập tay Dự phòng:**
   - `PACKAGE_USAGE_STATS` (UsageStatsManager): **tùy chọn**, mặc định chưa bật; app luôn hoạt động đầy đủ với nhập tay dự phòng (< 20s check-in, nhập nhanh giờ dùng app giải trí/số lần mở lại/số lần mở khóa). Khi người dùng cấp quyền trong Cài đặt, app tự động điền gợi ý (`auto-prefill`) giờ lên giường/thức dậy và đo phân mảnh/trì hoãn giờ ngủ.
   - `POST_NOTIFICATIONS` (Android 13+): **tùy chọn**, app yêu cầu khi người dùng bật nhắc nhở trong Cài đặt; 3 lô cố định và JITAI đều có công tắc bật/tắt cục bộ (mặc định bật cấu hình logic, chỉ bắn thông báo OS khi đã được cấp quyền).
   - Cảm biến ánh sáng (`Sensor.TYPE_LIGHT`): đọc một mẫu tức thời khi người dùng mở mục kiểm tra buổi tối hoặc khi nền chạy; nếu thiết bị/máy ảo không trả giá trị, dùng nhập tay (hoặc chọn mức ánh sáng nhanh: *Tối 5 lux / Đèn ấm 30 lux / Sáng gắt 150 lux*).
6. **A6 — Thang tự đánh giá tham khảo khi bật `CLINICAL_HINT`:** Cung cấp 3 bảng tự kiểm tra tham khảo offline ngay trong app gồm **ISI** (7 câu, 0–28 điểm), **ESS** (8 câu, 0–24 điểm) và **STOP-Bang** (8 câu Có/Không, 0–8 điểm) kèm khuyến cáo rõ ràng *"Chỉ mang tính tham khảo tự theo dõi, không phải chẩn đoán y khoa; hãy trao đổi với bác sĩ chuyên khoa giấc ngủ nếu triệu chứng kéo dài"*.
7. **A7 — Danh sách gói ứng dụng giải trí mặc định (cho `BPI_d` & JITAI xâm lấn giấc ngủ):** Cấu hình sẵn danh sách phổ biến (YouTube, TikTok, Facebook, Instagram, Reddit, X, Netflix, Threads) trong `app_settings` và cho phép người dùng chỉnh sửa/nhập tay `last_leisure_time` trực tiếp.
8. **A8 — Phản hồi khi không tập luyện trong ngày:** Khi `ex_duration_min == 0` (hoặc không có log vận động), $\text{Load} = 0 < 120$, $\Delta\text{SOL} = 0$, không vượt $\text{RPE}_{\max}$ $\Rightarrow x_{\text{exer}} = 80$ nếu $D_t \ge 4.0$ (nghỉ phục hồi nợ ngủ), ngược lại $65$. Nếu có nhiều buổi tập trong ngày: $\text{Load} = \sum (\text{duration}_i \times \text{rpe}_i)$, dùng buổi tập kết thúc gần giờ ngủ nhất (lớn nhất về $\Delta\text{SOL}$) cho phạt Leota và $\max(\text{rpe}_i)$ so với $\text{RPE}_{\max}(D_t)$.

---

## PHẦN 2: MÔ HÌNH DỮ LIỆU SQLITE TỐI GIẢN (CLEAN DATA MODEL — SCHEMA V1)

Bắt buộc bật `PRAGMA journal_mode = WAL;` và `PRAGMA foreign_keys = ON;` trên mọi kết nối (cả `AndroidSqlDatabase` lẫn `JvmSqliteDatabase`). Mọi thao tác ghi nhiều bảng nằm trong `database.inTransaction { ... }` dùng `BEGIN IMMEDIATE` và rollback trong `try/finally`.

### 2.1 `user_state` (Trạng thái cá nhân hóa bền vững — 1 dòng duy nhất `id = 1`)
| Cột | Kiểu SQLite | Mặc định (Ngày 0) | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `INTEGER PRIMARY KEY CHECK (id = 1)` | `1` | Singleton row |
| `s_base_mu` | `REAL NOT NULL` | `8.0` | Kỳ vọng hậu nghiệm $S_{\text{base}}$ (giờ) |
| `s_base_var` | `REAL NOT NULL` | `0.5625` | Phương sai hậu nghiệm $\sigma_n^2$ |
| `n_cal` | `INTEGER NOT NULL` | `0` | Số đêm đủ điều kiện hiệu chuẩn Bayes |
| `sum_tst_cal` | `REAL NOT NULL` | `0.0` | Tổng $\sum_{i=1}^n \text{TST}_i$ để tránh trôi sai số |
| `msf_sc` | `REAL NOT NULL` | `3.5` | Mid-sleep on free days sleep-corrected (giờ) |
| `circadian_phase_p` | `REAL NOT NULL` | `16.8` | Pha nhịp sinh học $p$ (giờ) |
| `tpm_s` | `REAL NOT NULL` | `13.82` | Trạng thái homeostat TPM tại lần thức gần nhất |
| `ump_s` | `REAL NOT NULL` | `176.0` | Biến UMP ngắn hạn $S$ (ms) |
| `ump_l` | `REAL NOT NULL` | `140.0` | Biến UMP dài hạn $L$ (ms) |
| `debt_eff` | `REAL NOT NULL` | `0.0` | Nợ ngủ hữu hiệu $D_t$ (giờ) |
| `ed50_mel` | `REAL NOT NULL` | `14.0` | Hằng số bán bão hòa quang sinh học (mlux) |
| `notif_fatigue_x` | `REAL NOT NULL` | `0.0` | Biến mệt mỏi thông báo $X_t$ |
| `last_fatigue_eval_ms` | `INTEGER NOT NULL` | `0` | Mốc epoch ms lần cập nhật $X_t$ gần nhất |
| `first_log_date` | `TEXT` | `NULL` | `YYYY-MM-DD` ngày log đầu tiên |
| `last_log_date` | `TEXT` | `NULL` | `YYYY-MM-DD` ngày log gần nhất |
| `last_weekly_recal_date` | `TEXT` | `NULL` | `YYYY-MM-DD` lần hiệu chuẩn Chủ nhật gần nhất |
| `updated_at_ms` | `INTEGER NOT NULL` | `0` | Epoch millis cập nhật gần nhất |

### 2.2 `daily_logs` (Nhật ký đầu vào hàng ngày)
| Cột | Kiểu SQLite | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `date_iso` | `TEXT PRIMARY KEY` | `YYYY-MM-DD` | Ngày logic thức dậy |
| `t_bed_raw_min` | `INTEGER NOT NULL` | `[0, 1439]` | Giờ lên giường (phút từ 00:00) |
| `t_wake_min` | `INTEGER NOT NULL` | `[0, 1439]` | Giờ thức dậy (phút từ 00:00) |
| `sol_min` | `INTEGER NOT NULL` | `>= 0` | Độ trễ vào giấc (phút) |
| `kss_morning` | `INTEGER NOT NULL` | `1..9` | Thang buồn ngủ Karolinska lúc dậy |
| `is_free_day` | `INTEGER NOT NULL` | `0` hoặc `1` | Ngày nghỉ không đặt báo thức |
| `t_sleep_hour` | `REAL NOT NULL` | `[0, 24)` | Giờ bắt đầu ngủ thực |
| `tst_hours` | `REAL NOT NULL` | `[0, 24)` | Thời lượng ngủ thực (giờ) |
| `continuous_wake_hours` | `REAL` | `NULL` hoặc `>= 0` | Thời gian thức liên tục trước giấc ngủ (nếu đo/nhập) |
| `last_leisure_min` | `INTEGER` | `NULL` hoặc `[0, 1439]` | Giờ dùng app giải trí cuối buổi tối |
| `reopen_cnt` | `INTEGER NOT NULL DEFAULT 0` | `>= 0` | Số lần mở lại app giải trí sau giờ ngủ mục tiêu |
| `ambient_lux` | `REAL` | `NULL` hoặc `>= 0` | Lux môi trường nhập tay / tóm tắt 3h trước ngủ |
| `scr_brightness` | `REAL` | `NULL` hoặc `[0, 1]` | Độ sáng màn hình chuẩn hóa 3h trước ngủ |
| `night_filter` | `INTEGER NOT NULL DEFAULT 0` | `0` hoặc `1` | Trạng thái lọc ánh sáng xanh |
| `screen_on_evening` | `INTEGER NOT NULL DEFAULT 0` | `0` hoặc `1` | Có bật màn hình trong 3h trước ngủ không |
| `score_view_count` | `INTEGER NOT NULL DEFAULT 0` | `>= 0` | Số lần mở màn hình xem điểm ngủ trong ngày |
| `created_at_ms` | `INTEGER NOT NULL` | | Epoch ms tạo bản ghi |
| `updated_at_ms` | `INTEGER NOT NULL` | | Epoch ms cập nhật |

### 2.3 `exercise_logs` (Nhật ký vận động — 0..N buổi/ngày)
| Cột | Kiểu SQLite | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `INTEGER PRIMARY KEY AUTOINCREMENT` | | ID tự tăng |
| `date_iso` | `TEXT NOT NULL` | `FOREIGN KEY REFERENCES daily_logs(date_iso) ON DELETE CASCADE` | Ngày logic |
| `duration_min` | `INTEGER NOT NULL` | `>= 0` | Thời lượng buổi tập (phút) |
| `end_time_min` | `INTEGER NOT NULL` | `[0, 1439]` | Giờ kết thúc buổi tập (phút từ 00:00) |
| `rpe` | `INTEGER NOT NULL` | `1..10` | Độ mệt chủ quan Session-RPE |
| `created_at_ms` | `INTEGER NOT NULL` | | Epoch ms |

### 2.4 `caffeine_logs` (Nhật ký caffeine — 0..N lần/ngày)
| Cột | Kiểu SQLite | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `INTEGER PRIMARY KEY AUTOINCREMENT` | | ID tự tăng |
| `date_iso` | `TEXT NOT NULL` | `FOREIGN KEY REFERENCES daily_logs(date_iso) ON DELETE CASCADE` | Ngày logic |
| `amount_mg` | `REAL NOT NULL` | `>= 0` | Lượng caffeine (mg) |
| `intake_time_min` | `INTEGER NOT NULL` | `[0, 1439]` | Thời điểm nạp (phút từ 00:00) |
| `created_at_ms` | `INTEGER NOT NULL` | | Epoch ms |

### 2.5 `deep_work_sessions` (Phiên Deep Work — 0..N phiên/ngày)
| Cột | Kiểu SQLite | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `INTEGER PRIMARY KEY AUTOINCREMENT` | | ID tự tăng |
| `date_iso` | `TEXT NOT NULL` | `FOREIGN KEY REFERENCES daily_logs(date_iso) ON DELETE CASCADE` | Ngày logic |
| `start_time_min` | `INTEGER NOT NULL` | `[0, 1439]` | Giờ bắt đầu phiên |
| `end_time_min` | `INTEGER NOT NULL` | `[0, 1439]` | Giờ kết thúc phiên |
| `duration_min` | `REAL NOT NULL` | `> 0` | Thời lượng phiên $T_{\text{sess}}$ (phút) |
| `dw_type` | `TEXT NOT NULL` | `'ANALYTICAL'` hoặc `'CREATIVE'` | Loại phiên |
| `unlock_cnt` | `INTEGER NOT NULL DEFAULT 0` | `>= 0` | Số lần mở khóa |
| `switch_cnt` | `INTEGER NOT NULL DEFAULT 0` | `>= 0` | Số lần chuyển app |
| `dist_min` | `REAL NOT NULL DEFAULT 0.0` | `>= 0` | Tổng phút xao nhãng $T_{\text{dist}}$ |
| `interruption_durations_json` | `TEXT NOT NULL DEFAULT '[]'` | JSON `List<Double>` | Danh sách $\Delta t_m$ (phút) |
| `afi_score` | `REAL NOT NULL DEFAULT 0.0` | `[0, 100]` | $\text{AFI}_h$ của phiên |
| `effective_dw_min` | `REAL NOT NULL DEFAULT 0.0` | `>= 0` | Thời lượng hiệu quả $E_{\text{DW}}$ (phút) |
| `created_at_ms` | `INTEGER NOT NULL` | | Epoch ms |

### 2.6 `evening_light_samples` (Mẫu cảm biến sáng & màn hình mỗi 5 phút trong 3h trước ngủ)
| Cột | Kiểu SQLite | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `INTEGER PRIMARY KEY AUTOINCREMENT` | | ID tự tăng |
| `date_iso` | `TEXT NOT NULL` | `FOREIGN KEY REFERENCES daily_logs(date_iso) ON DELETE CASCADE` | Ngày logic |
| `sample_time_min` | `INTEGER NOT NULL` | `[0, 1439]` | Mốc lấy mẫu |
| `ambient_lux` | `REAL NOT NULL` | `>= 0` | $E_{\text{amb}}(t)$ |
| `scr_brightness` | `REAL NOT NULL` | `[0, 1]` | $B_{\text{scr}}(t)$ |
| `night_filter` | `INTEGER NOT NULL` | `0` hoặc `1` | Trạng thái lọc ấm ($k_{\text{CCT}}$) |
| `screen_on` | `INTEGER NOT NULL` | `0` hoặc `1` | $\mathbb{I}_{\text{scr\_on}}(t)$ |
| `e_mel` | `REAL NOT NULL` | `>= 0` | $E_{\text{mel}}(t)$ |
| `m_supp` | `REAL NOT NULL` | `[0, 100]` | $M_{\text{supp}}(t)$ |

### 2.7 `daily_outputs` (Kết quả tính toán hiển thị lên UI)
| Cột | Kiểu SQLite | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `date_iso` | `TEXT PRIMARY KEY` | `FOREIGN KEY REFERENCES daily_logs(date_iso) ON DELETE CASCADE` | Ngày logic |
| `drs_score` | `REAL NOT NULL` | `[0, 100]` | Chỉ số Sẵn sàng Hàng ngày |
| `x_sleep` | `REAL NOT NULL` | `[0, 100]` | Trụ cột Giấc ngủ |
| `c_align` | `REAL NOT NULL` | `[0, 100]` | Trụ cột Nhịp sinh học |
| `x_exer` | `REAL NOT NULL` | `[0, 100]` | Trụ cột Vận động |
| `d_hyg` | `REAL NOT NULL` | `[0, 100]` | Trụ cột Vệ sinh số |
| `sri` | `REAL NOT NULL` | `[-100, 100]` | Sleep Regularity Index |
| `sjl` | `REAL NOT NULL` | `[0, 12]` | Social Jetlag (giờ) |
| `debt_eff` | `REAL NOT NULL` | `[0, 15]` | Nợ ngủ hữu hiệu $D_t$ (giờ) |
| `l_dw_min` | `REAL NOT NULL` | `[35, 90]` | Độ dài khối Deep Work khuyến nghị (phút) |
| `b_dw_min` | `REAL NOT NULL` | `[15, 25]` | Thời gian nghỉ giữa khối (phút) |
| `rpe_max` | `REAL NOT NULL` | `[5.0, 9.5]` | Trần cường độ vận động RPE |
| `alertness_curve_json` | `TEXT NOT NULL` | JSON 96 phần tử | Đường cong KSS & Alertness 24h |
| `recovery_plan_json` | `TEXT NOT NULL` | JSON 7 phần tử | Lịch ngủ bù 7 đêm |
| `nap_plan_json` | `TEXT` | JSON hoặc `NULL` | Gợi ý ngủ trưa chiến lược |
| `schedule_blocks_json` | `TEXT NOT NULL` | JSON 6 phần tử | 6 khung giờ tối ưu 24h |
| `safety_flags_json` | `TEXT NOT NULL` | JSON `Set<SafetyFlag>` | `BIFURCATION`, `DATA_DETOX`, `CLINICAL_HINT` |
| `is_learning_circadian` | `INTEGER NOT NULL` | `0` hoặc `1` | Cờ 14 ngày đầu học nhịp sinh học |
| `computed_at_ms` | `INTEGER NOT NULL` | | Epoch ms |

### 2.8 `notification_events` & `app_settings`
- `notification_events(id, date_iso, slot_type, category, title, body, triggered_at_ms, counted_as_jitai, fatigue_x_after)` — lịch sử thông báo cố định & JITAI để kiểm soát trần 2 lần/ngày và chống mệt mỏi.
- `app_settings(key TEXT PRIMARY KEY, value TEXT NOT NULL)` — cấu hình người dùng cục bộ (bật/tắt 3 lô cố định, bật/tắt JITAI, danh sách package app giải trí, tùy chọn fallback).

---

## PHẦN 3: DANH SÁCH 10 MODULE ĐỘC LẬP THEO THỨ TỰ PHỤ THUỘC (`F01` .. `F10`)

---

### Module `F01`: Tiền tố Thời gian Vòng tròn, Mốc Nửa đêm & An toàn Số học

1. **Phạm vi & Ranh giới:**
   - Cung cấp toàn bộ hàm toán học cơ sở về đồng hồ 24h, mốc nửa đêm, khoảng cách vòng tròn, trung bình vòng, kiểm tra tính hữu hạn (`isFinite`), `clip` và interface `Clock`.
   - Không phụ thuộc DB, không chứa logic giấc ngủ hay UI.
2. **Phụ thuộc:** Không có (nền tảng cho toàn bộ `F02..F10`).
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - $\text{mod}_{24}(x) = ((x \bmod 24.0) + 24.0) \bmod 24.0$
   - $\text{mod}_{1440}(m) = ((m \bmod 1440) + 1440) \bmod 1440$
   - $d_{\text{circ}}(a, b) = \min(|\text{mod}_{24}(a) - \text{mod}_{24}(b)|,\; 24.0 - |\text{mod}_{24}(a) - \text{mod}_{24}(b)|)$
   - Hiệu có dấu qua nửa đêm (giờ, miền $(-12, +12]$):
     $$\Delta_{\text{signed}}(t_1, t_2) = \begin{cases} \delta - 24, & \delta > 12 \\ \delta, & \delta \le 12 \end{cases}, \quad \text{với } \delta = \text{mod}_{24}(t_1 - t_2)$$
   - Trung bình vòng 24h cho tập $\{h_1, \dots, h_k\}$:
     $$\bar{h} = \text{mod}_{24}\!\left(\frac{24}{2\pi}\,\text{atan2}\!\left(\sum \sin\frac{2\pi h_i}{24},\; \sum \cos\frac{2\pi h_i}{24}\right)\right)$$
   - `clip(x, lo, hi)`: nếu `!x.isFinite()` ném `IllegalArgumentException` hoặc trả `lo` theo hàm an toàn `safeClip(x, lo, hi, fallback)`; ngược lại `min(hi, max(lo, x))`.
4. **Bất biến Bắt buộc:**
   - $\forall x \in \mathbb{R}\text{ hữu hạn}: \text{mod}_{24}(x) \in [0.0, 24.0)$, $d_{\text{circ}}(a, b) \in [0.0, 12.0]$, tính đối xứng $d_{\text{circ}}(a, b) = d_{\text{circ}}(b, a)$.
   - Không trả về `-0.0`, `NaN`, hoặc `Infinity`.
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F01-*`):**
   - `TC-F01-01` (**UT-01 phần $d_{\text{circ}}$**): $d_{\text{circ}}(23.5, 0.5) = 1.00\text{ h}$ ($\epsilon = 0.01\text{ h}$), đối xứng $d_{\text{circ}}(0.5, 23.5) = 1.00\text{ h}$.
   - `TC-F01-02`: `mod24(-0.5) == 23.5`, `mod24(24.0) == 0.0`, `mod1440(-15) == 1425`.
   - `TC-F01-03`: Trung bình vòng qua nửa đêm của `[23.5, 0.5]` bằng `0.0` (sai số $\epsilon = 10^{-6}$), không bị sai thành `12.0`.
   - `TC-F01-04`: `safeClip` chặn `Double.NaN`, `Double.POSITIVE_INFINITY`, `Double.NEGATIVE_INFINITY` và trả về giá trị hữu hạn trong `[lo, hi]`.
6. **Tiêu chí Hoàn thành:** 100% `TC-F01-*` pass qua `./gradlew :core:test`.

---

### Module `F02`: Tiền xử lý Giấc ngủ & Hiệu chuẩn Bayes $S_{\text{base}}$ (Module A)

1. **Phạm vi & Ranh giới:**
   - Tính giờ bắt đầu ngủ thực $t_{\text{sleep}}$, thời lượng ngủ thực $\text{TST}$ và cập nhật hậu nghiệm Bayes Chuẩn–Chuẩn cho nhu cầu ngủ cá nhân $S_{\text{base}}$.
   - Không tính nợ ngủ UMP hay đường cong TPM.
2. **Phụ thuộc:** `F01`.
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - **Tiền xử lý giấc ngủ:**
     $$t_{\text{sleep}} = \text{mod}_{24}\!\left(t_{\text{bed\_raw}} + \frac{\text{sol\_min}}{60}\right), \qquad \text{TST} = \text{mod}_{24}(t_{\text{wake}} - t_{\text{sleep}})$$
   - **Cập nhật $S_{\text{base}}$ (Bayes Chuẩn–Chuẩn):**
     - Chỉ cập nhật khi `is_free_day == true` **HOẶC** `kss_morning <= 3`.
     - Tiên nghiệm & phương sai quan sát cố định: $\mu_0 = 8.0$, $\sigma_0^2 = 0.5625$ ($0.75^2$), $\sigma_{\text{obs}}^2 = 0.4225$ ($0.65^2$).
     - Với $n$ đêm đã đủ điều kiện hiệu chuẩn và tổng $\sum_{i=1}^{n} \text{TST}_i$:
       $$\sigma_n^2 = \left(\frac{1}{\sigma_0^2} + \frac{n}{\sigma_{\text{obs}}^2}\right)^{-1}, \qquad \mu_n = \sigma_n^2 \left(\frac{\mu_0}{\sigma_0^2} + \frac{\sum_{i=1}^{n} \text{TST}_i}{\sigma_{\text{obs}}^2}\right), \qquad S_{\text{base}} = \text{clip}(\mu_n,\; 6.5,\; 9.5)$$
4. **Bất biến Bắt buộc:**
   - $t_{\text{sleep}} \in [0, 24)$, $\text{TST} \in [0, 24)$, $\sigma_n^2 > 0$ và đơn điệu giảm theo $n$, $S_{\text{base}} \in [6.5, 9.5]$.
   - Ngày đi làm (`is_free_day == false`) và buồn ngủ (`kss_morning >= 4`) KHÔNG làm thay đổi `n_cal`, `s_base_mu`, `s_base_var`.
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F02-*`):**
   - `TC-F02-01` (**UT-01 đầy đủ**): `t_bed_raw = 23:45` (1425p), `sol_min = 25`, `t_wake = 07:10` (430p) $\Rightarrow t_{\text{sleep}} = 00:10$ (`0.1667h`), $\text{TST} = 7.00\text{ h}$ ($\epsilon = 0.01\text{ h}$).
   - `TC-F02-02` (**Cold start**): `n_cal = 0` $\Rightarrow \mu_0 = 8.0$, $\sigma_0^2 = 0.5625$, $S_{\text{base}} = 8.0$.
   - `TC-F02-03` (**Điều kiện cổng Bayes**): Đêm đi làm `is_free_day = false, kss_morning = 5` không cập nhật `n_cal`; đêm đi làm `kss_morning = 3` hoặc `is_free_day = true, kss_morning = 6` có cập nhật đúng công thức $\sigma_n^2, \mu_n$.
   - `TC-F02-04` (**Biên clamp $S_{\text{base}}$**): Chuỗi 20 đêm tự do ngủ `5.0h` $\Rightarrow S_{\text{base}} = 6.5$; chuỗi 20 đêm tự do ngủ `11.0h` $\Rightarrow S_{\text{base}} = 9.5$.
6. **Tiêu chí Hoàn thành:** 100% `TC-F02-*` + regression `TC-F01-*` pass qua `./gradlew :core:test`.

---

### Module `F03`: Động học Tỉnh táo 24h (TPM) & Nợ ngủ Đa ngày (UMP + Caffeine) (Module B)

1. **Phạm vi & Ranh giới:**
   - Tính đường cong tỉnh táo 24h (`alertness_curve[96]`, bước 15 phút) theo mô hình TPM (Ingre 2014).
   - Cập nhật trạng thái nợ ngủ dị cân bằng UMP (`ump_S`, `ump_L` — Subramaniyan 2025), hàm tác động caffeine $g_{PD}(t, c)$, nợ ngủ hữu hiệu $D_t$, trụ cột giấc ngủ $x_{\text{sleep}}$, và cờ phân nhánh `BIFURCATION`.
   - Hỗ trợ xử lý thiếu dữ liệu nhiều ngày (missing days).
2. **Phụ thuộc:** `F01`, `F02`.
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - **1. TPM (Ingre 2014):**
     - Hằng số cố định: $ha = 14.3$, $la = 2.4$, $bl = 12.2$, $d = -0.0353$, $g = -0.38136$, $W_c = -5.72$, $W_d = -1.51$, $C_a = 2.5$, $U_m = -0.5$, $U_a = 0.5$, $k_{\text{deep}} = 0.80085$.
     - Pha nhịp sinh học: $p = \text{mod}_{24}(16.8 + (\text{MSF}_{\text{sc}} - 3.5))$.
     - **Khi ngủ** ($t_{as}$ giờ, bắt đầu từ $S_s$), đặt $bt = \frac{bl - S_s}{k_{\text{deep}}}$:
       $$S'(S_s, t_{as}) = \begin{cases} ha - (ha - S_s)e^{g \cdot t_{as}}, & S_s \ge bl \\ S_s + k_{\text{deep}}\,t_{as}, & S_s < bl \text{ và } t_{as} \le bt \\ ha - (ha - bl)e^{g(t_{as} - bt)}, & S_s < bl \text{ và } t_{as} > bt \end{cases}$$
     - **Khi thức** ($t_{aw}$ giờ kể từ $t_{\text{wake}}$, bắt đầu từ $S_w$):
       $$S(t_{aw}) = la + (S_w - la)e^{d \cdot t_{aw}}, \qquad W(t_{aw}) = W_c e^{W_d \cdot t_{aw}}$$
       $$C(tod) = C_a \cos\!\left(\frac{2\pi}{24}(tod - p)\right), \qquad U(tod) = U_m + U_a \cos\!\left(\frac{2\pi}{12}(tod - p - 3)\right)$$
       $$\text{KSS}(t) = \text{clip}\!\left(10.6 - 0.6\,[S(t) + C(t) + U(t) + W(t)],\; 1,\; 9\right), \qquad \text{Alertness}(t) = 100 \times \frac{9 - \text{KSS}(t)}{8}$$
     - Mảng `alertness_curve[96]`: đánh giá tại 96 mốc cách nhau 15 phút (0.25h) phủ 24 giờ kể từ `00:00` (hoặc kể từ `t_wake` kèm `tod` tương ứng — mỗi điểm lưu đủ `minuteOfDay`, `hoursAwake`, `kssRaw`, `alertnessRaw`, `caffeineFactor`, `kssEffective`, `alertnessEffective`).
   - **2. UMP (Subramaniyan 2025):**
     - Hằng số cố định: $U = 497.0$, $\tau_w = 23.0\text{ h}$, $\tau_s = 4.0\text{ h}$, $\tau_{LA} = 168.0\text{ h}$, $L_{\min} = -54.67$.
     - **Đoạn thức ($\Delta t$ giờ):**
       $$L_{\text{new}} = \max\!\left[U - (U - L_0)e^{-\Delta t/\tau_{LA}},\; L_{\min}\right], \qquad S_{\text{new}} = U - (U - S_0)e^{-\Delta t/\tau_w}$$
     - **Đoạn ngủ ($\Delta t$ giờ):** (lưu ý $S_{\text{new}}$ dùng $L_0$ trước giấc ngủ):
       $$L_{\text{new}} = \max\!\left[-2U + (2U + L_0)e^{-\Delta t/\tau_{LA}},\; L_{\min}\right]$$
       $$S_{\text{new}} = -2U + (2U + S_0)e^{-\Delta t/\tau_s} + (2U + L_0)\frac{\tau_{LA}}{\tau_{LA} - \tau_s}\left(e^{-\Delta t/\tau_{LA}} - e^{-\Delta t/\tau_s}\right)$$
   - **3. Caffeine ($g_{PD}$):** Liều $c$ (mg) nạp lúc $t_0$ (với $\Delta t_c = t - t_0 \ge 0$; nếu $\Delta t_c < 0$ thì $g_{PD} = 1.0$):
     $$g_{PD}(t, c) = \left[1 + 0.004 c \cdot \frac{2.06}{2.06 - 0.139}\left(e^{-0.139(t - t_0)} - e^{-2.06(t - t_0)}\right)\right]^{-1}$$
   - **4. Nợ ngủ hữu hiệu, $x_{\text{sleep}}$ & Cờ phân nhánh:**
     $$D_t = \max\!\left(0,\;\; \text{clip}\!\left(0.85\,D_{t-1} + (S_{\text{base}} - \text{TST}_t),\; 0,\; 15\right)\right)$$
     $$x_{\text{sleep}} = \text{clip}\!\left(100 - 87.5\,\max\!\left(0,\; \frac{S_{\text{base}} - \text{TST}_t}{S_{\text{base}}}\right) - 6.5\,D_t - 0.12\,\max(0,\; L_{\text{new}} + 22),\;\; 0,\;\; 100\right)$$
     - **Cờ `BIFURCATION`:** Bật khi thời gian thức liên tục $> 20.2\text{ h}$ **HOẶC** $\text{TST}_t < 3.8\text{ h}$.
4. **Bất biến Bắt buộc:**
   - $\text{KSS}(t) \in [1.0, 9.0]$, $\text{Alertness}(t) \in [0.0, 100.0]$, kích thước `alertness_curve.size == 96`.
   - $L_{\text{new}} \ge -54.67$, $D_t \in [0.0, 15.0]$, $x_{\text{sleep}} \in [0.0, 100.0]$, $g_{PD}(t, c) \in (0.0, 1.0]$.
   - Tăng nợ ngủ $D_t$ (giữ các yếu tố khác cố định) làm $x_{\text{sleep}}$ đơn điệu không tăng.
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F03-*`):**
   - `TC-F03-01` (**UT-06 phần b — `BIFURCATION`**): $\text{TST} = 3.5\text{ h} \Rightarrow$ bật `BIFURCATION`; $\text{TST} = 3.8\text{ h}$ và thức $20.2\text{ h}$ $\Rightarrow$ không bật; thức $20.3\text{ h} \Rightarrow$ bật `BIFURCATION`.
   - `TC-F03-02` (**TPM 3 nhánh ngủ + 96 điểm 24h**): Kiểm tra đủ 3 nhánh của $S'(S_s, t_{as})$ ($S_s \ge bl$, $S_s < bl \land t_{as} \le bt$, $S_s < bl \land t_{as} > bt$), quán tính giấc ngủ $W(0) = -5.72$, đủ 96 điểm hữu hạn trong biên.
   - `TC-F03-03` (**UMP thức/ngủ & biên $L_{\min}$**): Từ $S_0 = 176.0, L_0 = 140.0$, 16h thức + 8h ngủ khớp giá trị giải tích ($\epsilon = 0.05\text{ ms}$); kéo dài ngủ nhiều chu kỳ đảm bảo $L_{\text{new}} \ge -54.67$.
   - `TC-F03-04` (**Caffeine $g_{PD}$**): $t < t_0 \Rightarrow g_{PD} = 1.0$; $c = 200\text{ mg}$ sau 1 giờ $\Rightarrow g_{PD} < 1.0$ khớp công thức ($\epsilon = 10^{-4}$); $c = 0 \Rightarrow g_{PD} = 1.0$.
   - `TC-F03-05` (**$D_t$, $x_{\text{sleep}}$, Cold Start & Missing Days**): Kiểm tra phân rã $0.85 D_{t-1}$, clamp $[0, 15]$, thiếu 3 ngày liên tiếp không sinh `NaN` và $D$ giảm theo $0.85^3$, $x_{\text{sleep}} \in [0, 100]$.
6. **Tiêu chí Hoàn thành:** 100% `TC-F03-*` + regression `TC-F01..02` pass qua `./gradlew :core:test`.

---

### Module `F04`: Nhịp sinh học & Độ đều đặn (`SRI`, $\text{MSF}_{\text{sc}}$, `SJL`, $C_{\text{align}}$) (Module C)

1. **Phạm vi & Ranh giới:**
   - Chuyển đổi các đêm ngủ trong cửa sổ $N \in \{7, 14\}$ ngày thành ma trận nhị phân $s_{i,j} \in \{0, 1\}$ ($M = 1440$ phút/ngày).
   - Tính $\text{SRI}$, $SD_{\text{week}}$, $\text{MSW}$, $\text{MSF}$, $\text{MSF}_{\text{sc}}$, $\text{SJL}$, $C_{\text{align}}$ và pha mới $p$.
2. **Phụ thuộc:** `F01`, `F02`.
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - Ma trận $s_{i,j} \in \{0, 1\}$ trên $M = 1440$ phút/ngày (nếu giấc ngủ vắt qua nửa đêm, ví dụ `23:00–07:00`, đánh dấu $1$ ở `[1380..1439]` và `[0..419]` của ngày đó theo mốc 24h quy chuẩn):
     $$\text{SRI} = -100 + \frac{200}{M(N - 1)} \sum_{j=1}^{M} \sum_{i=1}^{N-1} \delta(s_{i,j}, s_{i+1,j})$$
     *(Trong đó $\delta(a, b) = 1$ nếu $a == b$, ngược lại $0$; khi có ngày thiếu giữa cửa sổ, tổng chạy trên $N_{\text{pairs}}$ cặp ngày liền kề có dữ liệu).*
   - Kiểu thời sinh học & Lệch pha xã hội (với $WD$ là số ngày đi làm quy đổi trên tuần $= 7 \cdot \frac{n_w}{n_w + n_f}$, $SO_w / SO_f$ tính bằng trung bình vòng 24h):
     $$SD_{\text{week}} = \frac{SD_w \cdot WD + SD_f \cdot (7 - WD)}{7}, \qquad \text{MSW} = \text{mod}_{24}\!\left(SO_w + \frac{SD_w}{2}\right), \qquad \text{MSF} = \text{mod}_{24}\!\left(SO_f + \frac{SD_f}{2}\right)$$
     $$\text{MSF}_{\text{sc}} = \begin{cases} \text{MSF}, & SD_f \le SD_w \\ \text{mod}_{24}\!\left(\text{MSF} - \dfrac{SD_f - SD_{\text{week}}}{2}\right), & SD_f > SD_w \end{cases}, \qquad \text{SJL} = d_{\text{circ}}(\text{MSF}, \text{MSW})$$
   - Trụ cột Đồng bộ Nhịp sinh học:
     $$C_{\text{align}} = \min\!\left(\text{clip}(\text{SRI},\; 0,\; 100),\;\; 100 \cdot \exp\!\left(-0.35\,\max(0,\; \text{SJL} - 0.5)^{1.5}\right)\right)$$
4. **Bất biến Bắt buộc:**
   - $\text{SRI} \in [-100, 100]$, $\text{SJL} \in [0, 12]$, $\text{MSF}_{\text{sc}} \in [0, 24)$, $C_{\text{align}} \in [0, 100]$.
   - Lịch ngủ giống hệt nhau mọi ngày $\Rightarrow \text{SRI} = 100$, $\text{SJL} = 0$, $C_{\text{align}} = 100$.
   - Cold start ($N < 2$) hoặc thiếu ngày không chia cho 0.
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F04-*`):**
   - `TC-F04-01` (**UT-02 nguyên bản — Bẫy điểm mù SRI**): T2–T6 ngủ `00:00–06:00` (`is_free_day = false`); T7–CN ngủ `01:00–10:30` (`is_free_day = true`) $\Rightarrow \text{SRI} \approx 92.4$, $\text{SJL} = 2.75\text{ h}$, $C_{\text{align}} \approx 30.7$ ($\epsilon = 0.5$).
   - `TC-F04-02` (**Hai nhánh $\text{MSF}_{\text{sc}}$ & ngủ qua nửa đêm**): Kiểm tra nhánh $SD_f \le SD_w$ ($\text{MSF}_{\text{sc}} = \text{MSF}$) và nhánh $SD_f > SD_w$ với lịch `23:30–07:30` vắt qua 00:00.
   - `TC-F04-03` (**Cold start & Thiếu ngày nghỉ**): $N = 0, 1$ ngày trả fallback an toàn không `NaN`; 7 ngày toàn ngày đi làm (0 ngày nghỉ) vẫn tính đúng $\text{SRI}$ và giữ nguyên `msf_sc` trước đó.
   - `TC-F04-04` (**Missing days trong cửa sổ 7 ngày**): Bỏ trống Thứ 4 $\Rightarrow$ tính $\text{SRI}$ trên các cặp liền kề hợp lệ (5 cặp thay vì 6), không lỗi hay chia cho 0.
6. **Tiêu chí Hoàn thành:** 100% `TC-F04-*` + regression `TC-F01..03` pass qua `./gradlew :core:test`.

---

### Module `F05`: Tối ưu hóa Lịch Ngủ bù 7 đêm & Ngủ trưa Chiến lược (Module D)

1. **Phạm vi & Ranh giới:**
   - Giải bài toán tối ưu bậc hai có ràng buộc trên 14 biến $(a_1..a_7, w_1..w_7)$ bằng thuật toán **Block Projected Coordinate Descent** thuần Kotlin (30 vòng lặp, không thư viện ngoài) để xuất `recovery_plan[7]`.
   - Áp dụng luật lập lịch ngủ trưa chiến lược (`nap_plan`).
2. **Phụ thuộc:** `F01`, `F03`, `F04`.
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - **1. Bài toán Tối ưu 7 đêm:** Với $D_0 = D_t$, hiệu suất trả nợ $\eta = 0.70$, mỗi đêm $k \in \{1..7\}$ chọn giờ đẩy ngủ sớm $a_k$ và giờ dậy muộn $w_k$:
     $$\min_{\mathbf{a}, \mathbf{w}} \; J(\mathbf{a}, \mathbf{w}) = \sum_{k=1}^{7} \left[ 2.5 D_k^2 + 15.0 w_k^2 + 2.0 a_k^2 + 4.0\left(\frac{w_k - a_k}{2}\right)^2 \right] + 10.0 D_7^2$$
     Ràng buộc:
     $$D_k = \max(0,\; D_{k-1} - 0.70(a_k + w_k)), \qquad 0 \le a_k \le 1.5, \qquad 0 \le w_k \le 0.75, \qquad a_k + w_k \le 1.75$$
     - **Thuật toán triển khai (Block Projected Coordinate Descent — 30 vòng lặp):** Vì ràng buộc kết hợp $a_k + w_k \le 1.75$ ghép cặp trực tiếp $(a_k, w_k)$ của cùng đêm $k$, ở mỗi đêm $k$ đặt $s_k = a_k + w_k \in [0, 1.75]$. Với $s_k$ cố định, phần phạt pha $15 w_k^2 + 2 a_k^2 + (w_k - a_k)^2 = 16 w_k^2 + 3(s_k - w_k)^2 - 2 w_k(s_k - w_k) = 21 w_k^2 - 8 s_k w_k + 3 s_k^2$ đạt cực tiểu giải tích duy nhất tại:
       $$w_k^*(s_k) = \text{clip}\!\left(\frac{4}{21} s_k,\; \max(0, s_k - 1.5),\; \min(0.75, s_k)\right), \qquad a_k^*(s_k) = s_k - w_k^*(s_k)$$
       Khi đó hàm mục tiêu theo $s_k \in [0, 1.75]$ là hàm lồi một biến, tối ưu hóa chính xác trên từng đêm $k = 1..7$ lặp 30 vòng (kết hợp kiểm tra điểm gãy $s_k$ nơi $D_j = 0$). Đảm bảo hội tụ về nghiệm KKT toàn cục mà vẫn thuần Kotlin, $O(1)$ thời gian thực thi (< 1ms).
     - Giờ ngủ/dậy từng đêm $k$: $\text{bed}_k = \text{mod}_{24}(T_{\text{bed}} - a_k)$, $\text{wake}_k = \text{mod}_{24}(T_{\text{wake}} + w_k)$.
   - **2. Luật Ngủ trưa Chiến lược (`nap_plan`):**
     - Kích hoạt khi $D_t \ge 2.0\text{ h}$ **HOẶC** $\text{KSS}_{\text{dự báo}}(T_{\text{wake}} + 7\text{ h}) \ge 6.0$.
     - Khung giờ đề xuất (tính theo giờ tương đối kể từ $T_{\text{wake}}$ rồi quy về `mod24`):
       $$[\text{start}_{\text{nap}},\; \text{end}_{\text{nap}}] = \left[T_{\text{wake}} + 6.5\text{ h},\;\; \min\!\left(T_{\text{wake}} + 8.5\text{ h},\; t_{\text{bed},1} - 7.0\text{ h}\right)\right]$$
       *(Nếu đầu cuối nhỏ hơn đầu bắt đầu do ngủ rất sớm, không khuyến nghị ngủ trưa để tránh phá giấc tối).*
     - Thời lượng: **20 phút** mặc định; **90 phút** CHỈ KHI $D_t \ge 5.0\text{ h}$ **VÀ** `is_free_day == true`.
4. **Bất biến Bắt buộc:**
   - $\forall k \in \{1..7\}: 0 \le a_k \le 1.5$, $0 \le w_k \le 0.75$, $a_k + w_k \le 1.75$, $D_k \ge 0$, $D_k \le D_{k-1}$.
   - $D_0 = 0 \Rightarrow \forall k: a_k = 0, w_k = 0, D_k = 0$.
   - Với mọi $D_0 > 0$: ưu tiên đẩy ngủ sớm hơn dậy muộn ($a_k \ge w_k$) do trọng số $15.0 w_k^2 \gg 2.0 a_k^2$.
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F05-*`):**
   - `TC-F05-01` (**UT-05 nguyên bản — Tối ưu ngủ bù 7 ngày**): $D_0 = 3.0\text{ h}$, lịch nền `23:00–07:00`, $a_{\max} = 1.5, w_{\max} = 0.75 \Rightarrow$ Đêm 1: ngủ sớm `~85p` (`21:35`), dậy muộn `~20p` (`07:20`), $D_1 \approx 1.77\text{ h}$ ($\epsilon = 5\text{ p}$, $\epsilon_{D_1} = 0.05\text{ h}$).
   - `TC-F05-02` (**Không nợ ngủ & Nợ cực đại**): $D_0 = 0.0 \Rightarrow$ toàn bộ $a_k = w_k = 0$; $D_0 = 15.0\text{ h} \Rightarrow$ mọi ràng buộc $a_k \le 1.5, w_k \le 0.75, a_k + w_k \le 1.75$ giữ tuyệt đối và $D_k$ giảm đơn điệu.
   - `TC-F05-03` (**Luật ngủ trưa**): (a) $D_t = 1.0, \text{KSS}_{T_w+7} = 4.0 \Rightarrow$ `null`; (b) $D_t = 2.0 \Rightarrow 20\text{ p}$; (c) $D_t = 0.5, \text{KSS}_{T_w+7} = 6.2 \Rightarrow 20\text{ p}$; (d) $D_t = 5.5, \text{is\_free\_day} = \text{false} \Rightarrow 20\text{ p}$; (e) $D_t = 5.5, \text{is\_free\_day} = \text{true} \Rightarrow 90\text{ p}$.
   - `TC-F05-04` (**Cắt khung giờ ngủ trưa theo $t_{\text{bed},1} - 7.0\text{ h}$**): Khi đêm 1 ngủ sớm `21:35`, đầu cuối khung ngủ trưa bị giới hạn không trễ hơn `14:35`.
6. **Tiêu chí Hoàn thành:** 100% `TC-F05-*` + regression `TC-F01..04` pass qua `./gradlew :core:test`.

---

### Module `F06`: Xếp lịch 24h & Động học Vận động Session-RPE (Module E)

1. **Phạm vi & Ranh giới:**
   - Tạo 6 khung giờ tối ưu 24h neo theo $\text{MSF}_{\text{sc}}$ và $S_{\text{base}}$.
   - Tính co giãn khối Deep Work ($L_{\text{DW}}$, $B_{\text{DW}}$), trần vận động ($\text{RPE}_{\max}$), hàm phạt tập tối Leota 2025 ($B_{\min}$, $\Delta\text{SOL}$) và trụ cột vận động ($x_{\text{exer}}$).
2. **Phụ thuộc:** `F01`, `F02`, `F03`, `F04`.
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - **1. Neo khung giờ 24h:**
     $$T_{\text{wake}} = \text{mod}_{24}(\text{MSF}_{\text{sc}} + 0.5\,S_{\text{base}}), \qquad T_{\text{bed}} = \text{mod}_{24}(\text{MSF}_{\text{sc}} - 0.5\,S_{\text{base}})$$
     - Khởi động & Ánh sáng: $[T_{\text{wake}},\; T_{\text{wake}} + 1.5\text{ h}]$
     - Peak 1 (Deep Work Phân tích): $[T_{\text{wake}} + 2.0\text{ h},\; T_{\text{wake}} + 5.0\text{ h}]$
     - Vùng trũng sinh học (Shallow Work / Nap): $[T_{\text{wake}} + 6.5\text{ h},\; T_{\text{wake}} + 8.5\text{ h}]$
     - Peak Thể chất (Vận động): $[T_{\text{wake}} + 8.5\text{ h},\; T_{\text{bed}} - B_{\min}]$ *(dùng $B_{\min}$ tương ứng mức tập dự kiến ở $\text{RPE}_{\max}(D_t)$ hoặc phiên tập vừa log; nếu đầu cuối sớm hơn đầu bắt đầu thì kẹp tối thiểu không đảo ngược)*
     - Off-Peak (Sáng tạo / Ôn nhẹ): $[T_{\text{wake}} + 9.0\text{ h},\; T_{\text{bed}} - 2.0\text{ h}]$
     - Wind-down: $[T_{\text{bed}} - 2.0\text{ h},\; T_{\text{bed}}]$
   - **2. Co giãn khối Deep Work & Trần Vận động:**
     $$L_{\text{DW}}(D_t) = \text{clip}\!\left(90\,e^{-0.10 D_t},\; 35,\; 90\right)\text{ phút}, \qquad B_{\text{DW}}(D_t) = \text{clip}\!\left(15 + 1.5 D_t,\; 15,\; 25\right)\text{ phút}$$
     $$\text{RPE}_{\max}(D_t) = \text{clip}\!\left(10.0\,(1 - 0.055 D_t),\; 5.0,\; 9.5\right)$$
   - **3. Hàm phạt Tập tối (Leota 2025) & $x_{\text{exer}}$:**
     - Ánh xạ $\text{RPE} \rightarrow S_{\text{norm}}$: $1\text{--}3 \rightarrow 0.25$; $4\text{--}6 \rightarrow 0.50$; $7\text{--}8 \rightarrow 0.75$; $9\text{--}10 \rightarrow 1.00$.
     - Với $\Delta t = t_{\text{bed,hab}} - t_{\text{ex\_end}}$ (giờ, xử lý qua nửa đêm: đặt $\delta = \text{mod}_{24}(t_{\text{bed,hab}} - t_{\text{ex\_end}})$; nếu $\delta > 20.0$ tức tập muộn sau giờ ngủ thói quen $\Rightarrow \Delta t = 0.0$, ngược lại $\Delta t = \delta$):
       $$B_{\min} = 1.0 + 3.0\,S_{\text{norm}}^{1.5}\text{ (giờ)}, \qquad \Delta\text{SOL} = 21.75\,S_{\text{norm}}^{1.5}\,\left[\max(0,\; 4.0 - \Delta t)\right]^{0.727}\text{ (phút)}$$
     - Tính $\text{Load} = \text{ex\_duration\_min} \times \text{ex\_rpe}$.
     - Điểm nền:
       $$x_{\text{base}} = \begin{cases} 85 + 15 \cdot \min\!\left(1,\; \dfrac{\text{Load} - 120}{280}\right), & \text{Load} \ge 120 \\ 80, & \text{Load} < 120 \text{ và } D_t \ge 4.0 \\ 65, & \text{Load} < 120 \text{ và } D_t < 4.0 \end{cases}$$
     - Trụ cột Vận động:
       $$x_{\text{exer}} = \text{clip}\!\left(x_{\text{base}} - 0.8\,\Delta\text{SOL} - 12\,\max(0,\; \text{ex\_rpe} - \text{RPE}_{\max}(D_t)),\; 0,\; 100\right)$$
4. **Bất biến Bắt buộc:**
   - $L_{\text{DW}} \in [35, 90]$, $B_{\text{DW}} \in [15, 25]$, $\text{RPE}_{\max} \in [5.0, 9.5]$, $B_{\min} \in [1.375, 4.0]$, $\Delta\text{SOL} \ge 0$, $x_{\text{exer}} \in [0, 100]$.
   - Luôn sinh đủ 6 khối lịch với mọi mốc thời gian chuẩn hóa trong $[0, 24)$.
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F06-*`):**
   - `TC-F06-01` (**UT-04 nguyên bản — Hàm phạt Tập tối Leota**): (a) $\text{RPE} = 9$ ($S_{\text{norm}} = 1.0$), $\Delta t = 2.0\text{ h} \Rightarrow B_{\min} = 4.0\text{ h}$, $\Delta\text{SOL} \approx 36.0\text{ p}$; (b) $\Delta t = 4.0\text{ h} \Rightarrow \Delta\text{SOL} = 0.0\text{ p}$ ($\epsilon = 0.5\text{ p}$).
   - `TC-F06-02` (**UT-06 phần a — Co giãn Deep Work & Trần RPE**): $D_t = 4.0\text{ h} \Rightarrow L_{\text{DW}} \approx 60\text{ p}$, $B_{\text{DW}} = 21\text{ p}$, $\text{RPE}_{\max} = 7.8$ ($\epsilon = 1.0$).
   - `TC-F06-03` (**Tập tối vắt qua nửa đêm & Tập vượt trần RPE**): $t_{\text{bed,hab}} = 00:30$, $t_{\text{ex\_end}} = 22:30 \Rightarrow \Delta t = 2.0\text{ h}$; tập `RPE = 9` khi $D_t = 4.0$ ($\text{RPE}_{\max} = 7.8$) bị trừ thêm $12 \times 1.2 = 14.4$ điểm.
   - `TC-F06-04` (**Ngày không tập luyện & Bảo vệ nợ ngủ cao**): `Load = 0`: khi $D_t = 1.0 \Rightarrow x_{\text{exer}} = 65$; khi $D_t = 4.0 \Rightarrow x_{\text{exer}} = 80$.
   - `TC-F06-05` (**6 khung giờ neo quanh nửa đêm**): Kiểm tra đủ 6 khung giờ với `MSF_sc = 3.5, S_base = 8.0` ($T_{\text{wake}} = 7.5, T_{\text{bed}} = 23.5$) và người cú đêm `MSF_sc = 6.0, S_base = 8.0` ($T_{\text{wake}} = 10.0, T_{\text{bed}} = 02:00$).
6. **Tiêu chí Hoàn thành:** 100% `TC-F06-*` + regression `TC-F01..05` pass qua `./gradlew :core:test`.

---

### Module `F07`: Vệ sinh Số 3 Kênh & Chỉ số Sẵn sàng Không Bù trừ (`DRS`) (Module F)

1. **Phạm vi & Ranh giới:**
   - Tính 3 kênh sử dụng điện thoại ($\text{AFI}_h$ & $E_{\text{DW}}$, $E_{\text{mel}}$ & $M_{\text{supp}}$, $\text{BPI}_d$), tổng hợp trụ cột $D_{\text{hyg}}$.
   - Tổng hợp 4 trụ cột $[x_{\text{sleep}}, C_{\text{align}}, x_{\text{exer}}, D_{\text{hyg}}]$ thành chỉ số sẵn sàng không bù trừ $\text{DRS} = \text{WAMPI}^- \times G(x_{\text{sleep}})$.
2. **Phụ thuộc:** `F01`, `F03`, `F04`, `F06`.
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - **1. Phân mảnh Chú ý (Deep Work):** Với tốc độ theo giờ $N_{\text{unlock},h} = \frac{\text{unlock\_cnt}}{T_{\text{sess}}/60}$, $N_{\text{switch},h} = \frac{\text{switch\_cnt}}{T_{\text{sess}}/60}$ (chặn $T_{\text{sess}} > 0$):
     $$\text{AFI}_h = 100\left(1 - \exp\!\left[-(0.18\,N_{\text{unlock},h} + 0.08\,N_{\text{switch},h})\right]\right)$$
     $$E_{\text{DW}} = \max\!\left(0,\;\; T_{\text{sess}} - T_{\text{dist}} - \sum_{m=1}^{N_{\text{int}}} \min(\Delta t_m,\; 15)\right)$$
     $\overline{\text{AFI}}_{\text{work}}$ là trung bình theo thời lượng các phiên Deep Work trong ngày ($0.0$ nếu không có phiên).
   - **2. Quang sinh học Buổi tối (3h trước `t_bed_target`):** $k_{\text{CCT}} = 0.25$ (bật lọc ấm) hoặc $1.0$ (tắt), $c_{\text{amb}} = 0.7$, $\text{ED}_{50} = 14.0$:
     $$E_{\text{mel}}(t) = c_{\text{amb}} E_{\text{amb}}(t) + \mathbb{I}_{\text{scr\_on}}(t) \cdot 45 \cdot B_{\text{scr}}(t) \cdot k_{\text{CCT}}(t)$$
     $$M_{\text{supp}}(t) = \frac{100}{1 + \left(\dfrac{\text{ED}_{50}}{\max(E_{\text{mel}}(t),\; 10^{-3})}\right)^{1.5}}$$
     $\overline{M}_{\text{supp,3h}}$ là trung bình $M_{\text{supp}}(t)$ trên các mẫu trong 3h trước `t_bed_target` (hoặc mẫu đơn nhập tay nếu không có chuỗi mẫu).
   - **3. Trì hoãn Giờ ngủ & $D_{\text{hyg}}$:**
     - Độ trễ $\Delta_{\text{bpi}} = \max(0,\; \Delta_{\text{signed\_min}}(t_{\text{last\_leisure}},\; t_{\text{bed,target}}))$ tính theo **phút** (xử lý qua nửa đêm: ví dụ `t_bed_target = 23:30`, `t_last_leisure = 00:15` $\Rightarrow +45$ phút; nếu `t_last_leisure` sớm hơn `t_bed_target` trong khoảng 6 giờ trước ngủ $\Rightarrow 0$ phút).
     $$\text{BPI}_d = \Delta_{\text{bpi}} \cdot (1 + 0.15\,N_{\text{reopen}})$$
     $$D_{\text{hyg}} = 100 - \text{clip}\!\left(0.35\,\overline{\text{AFI}}_{\text{work}} + 0.35\,\overline{M}_{\text{supp,3h}} + 0.30\,\min(100,\; 1.25\,\text{BPI}_d),\; 0,\; 100\right)$$
   - **4. Chỉ số Sẵn sàng Hàng ngày (DRS):** Với $x = [x_{\text{sleep}},\; C_{\text{align}},\; x_{\text{exer}},\; D_{\text{hyg}}]$, $w = [0.35,\; 0.25,\; 0.20,\; 0.20]$:
     $$\mu_w = \sum_{j=1}^{4} w_j x_j, \qquad \sigma_w^2 = \sum_{j=1}^{4} w_j (x_j - \mu_w)^2, \qquad \text{WAMPI}^- = \max\!\left(0,\; \mu_w - \frac{\sigma_w^2}{\max(\mu_w,\; 10^{-6})}\right)$$
     $$G(x_{\text{sleep}}) = 0.50 + \frac{0.50}{1 + \exp(-0.12\,(x_{\text{sleep}} - 45))}, \qquad \text{DRS} = \text{WAMPI}^- \times G(x_{\text{sleep}})$$
4. **Bất biến Bắt buộc:**
   - $\text{AFI}_h \in [0, 100]$, $E_{\text{DW}} \in [0, T_{\text{sess}}]$, $E_{\text{mel}} \ge 0$, $M_{\text{supp}} \in [0, 100]$, $\text{BPI}_d \ge 0$, $D_{\text{hyg}} \in [0, 100]$, $\text{WAMPI}^- \in [0, 100]$, $G(x_{\text{sleep}}) \in [0.5, 1.0]$, $\text{DRS} \in [0, 100]$.
   - Tính không bù trừ: Khi $x_{\text{sleep}}$ thấp ($20$), ngay cả khi 3 trụ cột kia rất cao ($80, 90, 95$), $\text{DRS}$ vẫn thấp ($< 30$).
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F07-*`):**
   - `TC-F07-01` (**UT-03 nguyên bản — Cổng DRS Không bù trừ**): $x = [20, 80, 90, 95]$, $w = [0.35, 0.25, 0.20, 0.20] \Rightarrow \mu_w = 64.0$, $\text{WAMPI}^- \approx 47.3$, $G(20) \approx 0.524$, $\text{DRS} \approx 24.8$ ($\epsilon = 0.2$).
   - `TC-F07-02` (**AFI & $E_{\text{DW}}$**): 0 mở khóa/chuyển app $\Rightarrow \text{AFI}_h = 0, E_{\text{DW}} = T_{\text{sess}}$; ngắt quãng dài 25p bị trần ở 15p trong tổng $\sum \min(\Delta t_m, 15)$; phiên $T_{\text{sess}} = 0$ không chia cho 0.
   - `TC-F07-03` (**Quang sinh học buổi tối**): Phòng tối hoàn toàn $E_{\text{amb}} = 0$, tắt màn hình $\Rightarrow E_{\text{mel}} = 0$, $M_{\text{supp}} < 0.01$ (không chia cho 0); bật `night_filter = true` ($k_{\text{CCT}} = 0.25$) giảm mạnh $E_{\text{mel}}$ và $M_{\text{supp}}$ so với `false` ($k_{\text{CCT}} = 1.0$).
   - `TC-F07-04` (**$\text{BPI}_d$ qua nửa đêm & $D_{\text{hyg}}$**): `t_bed_target = 23:30`, `t_last_leisure = 00:15`, `reopen_cnt = 2` $\Rightarrow \Delta_{\text{bpi}} = 45\text{ p}$, $\text{BPI}_d = 45 \times 1.30 = 58.5$; `t_last_leisure = 22:00` $\Rightarrow \text{BPI}_d = 0$.
   - `TC-F07-05` (**Biên cực đoan DRS**): $x = [0, 0, 0, 0] \Rightarrow \text{DRS} = 0.0$ (không `NaN` nhờ `max(mu_w, 1e-6)`); $x = [100, 100, 100, 100] \Rightarrow \text{DRS} \in [99.9, 100.0]$.
6. **Tiêu chí Hoàn thành:** 100% `TC-F07-*` + regression `TC-F01..06` pass qua `./gradlew :core:test`.

---

### Module `F08`: Hệ thống Thông báo Thông minh (`JITAI`) & Chống Mệt mỏi ($X_t$)

1. **Phạm vi & Ranh giới:**
   - Sinh 3 lô thông báo cố định hàng ngày (không tính vào trần JITAI và không làm tăng $X_t$).
   - Đánh giá thời gian thực 2 bộ kích hoạt JITAI, kiểm soát giới hạn tối đa 2 lần/ngày, mệt mỏi thông báo $X_t$ và chặn trong phiên Deep Work.
   - Định nghĩa interface `NotificationScheduler` và `ScreenUsageProvider` trong `:core`.
2. **Phụ thuộc:** `F01`, `F05`, `F06`, `F07`.
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - **3 Lô thông báo cố định:**
     1. *Sáng* ($\text{mod}_{24}(T_{\text{wake}} + 0.5\text{ h})$): Điểm DRS (ẩn số nếu `DATA_DETOX` bật), khung giờ Peak 1, độ dài khối $L_{\text{DW}}$.
     2. *Đầu chiều* ($\text{mod}_{24}(T_{\text{wake}} + 6.0\text{ h})$): Nhắc đi bộ sau ăn + gợi ý ngủ trưa (kèm giờ & 20p/90p nếu `nap_plan != null`).
     3. *Tối* ($\text{mod}_{24}(t_{\text{bed,target}} - 1.5\text{ h})$): Giờ lên giường tối nay (`bed_1` từ kế hoạch ngủ bù) + nhắc giảm sáng/bật lọc ấm.
   - **Cảnh báo JITAI thời gian thực (Tối đa 2 lần/ngày):**
     - Biến mệt mỏi: $X_{\text{decayed}} = X_{t-1} \cdot 0.95^{\max(0, \Delta h)}$, sau đó $X_t = X_{\text{decayed}} + \mathbb{I}_{E_t}$ (với $\Delta h = 1\text{ h} \Rightarrow X_t = 0.95 X_{t-1} + \mathbb{I}_{E_t}$).
     - **Điều kiện tạm ngưng (chặn gửi):**
       - `X_decayed > 2.5`, HOẶC
       - `isInDeepWorkSession == true`, HOẶC
       - `jitaiSentToday >= 2`.
     - **Trigger 1 — Xâm lấn giấc ngủ:** $\Delta_{\text{signed\_min}}(t_{\text{now}}, t_{\text{bed,target}}) > 15$ phút **VÀ** `continuousLeisureMin > 10` phút.
     - **Trigger 2 — Ngồi tĩnh tại:** `continuousScreenOnMin > 60` phút **VÀ** `!isInDeepWorkSession`.
   - **Giọng điệu UX Copy:** Luôn diễn đạt theo hệ quả sinh học trực quan (ví dụ: *"Ngủ muộn thêm 30 phút sẽ làm giảm đỉnh tập trung sáng mai"*), không phán xét.
4. **Bất biến Bắt buộc:**
   - Tổng số JITAI gửi trong 1 ngày không bao giờ vượt quá 2; 3 lô cố định không ảnh hưởng biến đếm JITAI hay $X_t$.
   - $X_t \ge 0$ luôn hữu hạn.
   - Khi đang trong Deep Work, tuyệt đối không phát JITAI.
   - Khi `DATA_DETOX` hoạt động, thông báo sáng tuyệt đối không chứa con số điểm DRS.
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F08-*`):**
   - `TC-F08-01` (**3 Lô cố định & `DATA_DETOX`**): Kiểm tra đúng 3 mốc giờ (kể cả qua nửa đêm), nội dung sáng có DRS khi bình thường và ẩn số DRS khi `DATA_DETOX` bật; chiều có gợi ý ngủ trưa khi `nap_plan != null`.
   - `TC-F08-02` (**Trần 2 JITAI/ngày & Mệt mỏi $X_t$**): Kiểm tra $X_t = 0.95 X_{t-1} + 1$; gửi quá 2 lần trong ngày bị chặn; khi $X > 2.5$ bị tạm ngưng cho tới khi suy giảm $\le 2.5$.
   - `TC-F08-03` (**Trigger Xâm lấn giấc ngủ qua nửa đêm**): `t_bed_target = 23:50`, `t_now = 00:10` (+20p > 15p), `leisure = 12p > 10p` $\Rightarrow$ kích hoạt; `leisure = 10p` $\Rightarrow$ không kích hoạt.
   - `TC-F08-04` (**Trigger Ngồi tĩnh tại & Chặn trong Deep Work**): Màn hình bật 61p ngoài Deep Work $\Rightarrow$ kích hoạt; 60p $\Rightarrow$ không kích hoạt; 75p trong Deep Work $\Rightarrow$ bị chặn.
6. **Tiêu chí Hoàn thành:** 100% `TC-F08-*` + regression `TC-F01..07` pass qua `./gradlew :core:test`.

---

### Module `F09`: Hàng rào An toàn & Tự kiểm tra Phi Chẩn đoán (`BIFURCATION`, `DATA_DETOX`, `CLINICAL_HINT`)

1. **Phạm vi & Ranh giới:**
   - Đánh giá tập cờ an toàn `safety_flags` từ dữ liệu ngày hiện tại và lịch sử 21 ngày gần nhất.
   - Cung cấp bộ câu hỏi & chấm điểm tham khảo offline **ISI**, **ESS**, **STOP-Bang** (thuần tham khảo, phi chẩn đoán).
2. **Phụ thuộc:** `F02`, `F03`, `F04`.
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - **`BIFURCATION`:** Kế thừa từ F03 (`continuousWakeHours > 20.2 || tstHours < 3.8`).
   - **`DATA_DETOX` (Chống orthosomnia):**
     - Bật khi **mở màn hình điểm ngủ $> 5$ lần/ngày** (`scoreViewCount > 5`) **KẾT HỢP** tình trạng `sol_min >= 45` kéo dài **$> 14$ ngày** (tức ít nhất 15 ngày gần nhất có `sol_min >= 45`).
     - Hành vi: UI ẩn điểm DRS số tuyệt đối, thay bằng thẻ gợi ý hành vi nhẹ nhàng.
   - **`CLINICAL_HINT` (Gợi ý tự kiểm tra tham khảo — phi chẩn đoán):**
     - Bật khi thỏa **một trong hai điều kiện**:
       1. `sol_min >= 45` xuất hiện $\ge 3$ đêm/tuần trong **3 tuần liên tiếp** (cửa sổ 21 ngày gần nhất chia 3 tuần 7 ngày, mỗi tuần đều có $\ge 3$ đêm `sol_min >= 45`), **HOẶC**
       2. Ngủ đủ $\text{TST} \ge 7.5\text{ h}$ đều đặn suốt **14 ngày** liên tiếp **NHƯNG** `kss_morning >= 7` liên tục trong cả 14 ngày đó.
     - Hành vi: Mở nút/thẻ truy cập bảng tự kiểm tra tham khảo (**ISI**, **ESS**, **STOP-Bang**), kèm khuyến cáo phi chẩn đoán bắt buộc.
4. **Bất biến Bắt buộc:**
   - Không bao giờ gắn nhãn chẩn đoán bệnh lý (như "Bạn bị mất ngủ mãn tính" / "Bạn mắc ngưng thở khi ngủ").
   - Cold start ($< 14$ ngày dữ liệu) không kích hoạt sai `DATA_DETOX` hay `CLINICAL_HINT`.
   - Thiếu ngày trong chuỗi 21 ngày không gây crash hay đọc vượt chỉ số mảng.
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F09-*`):**
   - `TC-F09-01` (**Biên `DATA_DETOX`**): 15 ngày `sol_min >= 45` + 6 lần xem điểm $\Rightarrow$ bật `DATA_DETOX`; 14 ngày + 6 lần xem $\Rightarrow$ tắt; 15 ngày + 5 lần xem $\Rightarrow$ tắt.
   - `TC-F09-02` (**`CLINICAL_HINT` Điều kiện 1 — Khó vào giấc 3 tuần**): 3 tuần liên tiếp mỗi tuần 3 đêm `sol_min = 45` $\Rightarrow$ bật; tuần giữa chỉ có 2 đêm `sol_min = 45` $\Rightarrow$ tắt.
   - `TC-F09-03` (**`CLINICAL_HINT` Điều kiện 2 — Ngủ đủ vẫn buồn ngủ**): 14 ngày liên tiếp `TST >= 7.5` và `kss_morning >= 7` $\Rightarrow$ bật; có 1 ngày `kss_morning = 6` hoặc `TST = 7.0` $\Rightarrow$ tắt.
   - `TC-F09-04` (**Thang điểm tham khảo ISI / ESS / STOP-Bang & Cold start**): Kiểm tra tính điểm đúng khoảng (ISI `0..28`, ESS `0..24`, STOP-Bang `0..8`), luôn kèm thông điệp phi chẩn đoán; dữ liệu 5 ngày không bật nhầm cờ dài hạn.
6. **Tiêu chí Hoàn thành:** 100% `TC-F09-*` + regression `TC-F01..08` pass qua `./gradlew :core:test`.

---

### Module `F10`: Điều phối Pipeline Ngày/Tuần, Auto-Prefill, SQLite Transaction & Backup JSON (`BioEngineCoordinator`)

1. **Phạm vi & Ranh giới:**
   - Kết nối toàn bộ `F01..F09` với tầng lưu trữ SQLite (`SqlDatabase`, `BioEngineRepository`) để thực hiện:
     1. `getMorningPrefill(date)`: Gợi ý `t_bed_raw` & `t_wake` từ `ScreenUsageProvider` (nếu có quyền & dữ liệu hợp lệ), ngược lại fallback về `T_bed` / `T_wake` theo `UserState`.
     2. `submitDailyCheckIn(input)` & `recalculateDay(date)`: Chạy toàn bộ pipeline `F02 -> F03 -> F04 -> F05 -> F06 -> F07 -> F09 -> F08 (3 fixed slots)` và ghi nguyên tử trong 1 transaction `BEGIN IMMEDIATE`.
     3. `logExercise`, `logCaffeine`, `saveDeepWorkSession`, `recordEveningLightSample`, `recordScoreScreenView`: Cập nhật log trong ngày và tính lại `DailyOutput` tức thời.
     4. `runWeeklyRecalibration(date)`: Hiệu chuẩn Chủ nhật tối (cập nhật `msf_sc`, `circadian_phase_p`, rà soát hàng rào an toàn).
     5. `exportBackupJson()` & `importBackupJson(json)`: Sao lưu/khôi phục 100% cục bộ bằng `kotlinx-serialization-json`.
2. **Phụ thuộc:** `F01` đến `F09` và `SqlDatabase` (Phase 0).
3. **Công thức Toán học & Quy tắc Nghiệp vụ Chi tiết:**
   - Mọi công thức gọi trực tiếp từ `F01..F09`, không nhân bản công thức.
   - Hỗ trợ **cập nhật/sửa lại log của chính ngày hôm nay** (idempotent re-submit cho cùng `date_iso`): lưu bản chụp `UserState` trước ngày hoặc chỉ cập nhật tích lũy Bayes/UMP một lần cho mỗi `date_iso` (bằng cách lưu thêm bảng nhỏ hoặc replay an toàn từ snapshot trước ngày) để sửa nhầm check-in buổi sáng không bị cộng đúp nợ ngủ hay `n_cal`! *(Quyết định thiết kế sạch: lưu `daily_state_snapshots(date_iso PRIMARY KEY, state_before_json)` trong Schema v1 để sửa lại log ngày hiện tại luôn idempotent 100%!).*
   - Khi có lỗi ngoại lệ trong quá trình lưu/tính, transaction rollback hoàn toàn (không để lại trạng thái nửa vời).
4. **Bất biến Bắt buộc:**
   - Toàn bộ ghi nhiều bảng đều nguyên tử (ACID); kiểm chứng `PRAGMA foreign_keys = ON`.
   - Sửa lại check-in cùng một ngày 2 lần cho ra **đúng hệt** kết quả như chỉ nhập 1 lần (idempotency — không bị cộng dồn `n_cal` hay `debt_eff` sai!).
   - Export $\rightarrow$ DB mới $\rightarrow$ Import bảo toàn 100% dữ liệu.
5. **Bộ Kịch bản Kiểm thử Bắt buộc (`TC-F10-*`):**
   - `TC-F10-01` (**Cold Start Ngày 0 $\rightarrow$ Ngày 1 $\rightarrow$ Ngày 14 trên SQLite thật**): Kiểm chứng `isLearningCircadian` chuyển từ `true` (ngày 1..13) sang `false` (ngày 14), toàn bộ chỉ số hữu hạn, DB lưu đủ `daily_logs`, `daily_outputs`, `user_state`.
   - `TC-F10-02` (**Idempotent sửa check-in trong ngày**): Nhập check-in ngày 1, sau đó sửa `sol_min` & `kss_morning` và lưu lại $\Rightarrow$ `n_cal`, `debt_eff`, `ump_S`, `ump_L` không bị nhân đôi.
   - `TC-F10-03` (**Missing 3-day gap + Weekly Recalibration**): Log ngày 1..5, bỏ trống ngày 6..8, log ngày 9..14 và chạy `runWeeklyRecalibration` $\Rightarrow$ cập nhật `msf_sc`, `circadian_phase_p` chính xác, không `NaN`.
   - `TC-F10-04` (**Auto-Prefill có quyền vs không có quyền + Transaction Rollback**): Có `ScreenUsageProvider` trả giờ tắt màn hình/mở khóa hợp lệ $\rightarrow$ dùng giá trị thiết bị; không có quyền $\rightarrow$ fallback về `T_bed`/`T_wake`; mô phỏng lỗi giữa transaction xác nhận rollback sạch.
   - `TC-F10-05` (**Backup JSON Export / Import**): Xuất JSON từ DB 1, nhập vào DB 2 in-memory trống $\Rightarrow$ `UserState`, `DailyLog`, `ExerciseLog`, `CaffeineLog`, `DeepWorkSession`, `DailyOutput` khớp 100%.
6. **Tiêu chí Hoàn thành:** 100% `TC-F10-*` + toàn bộ regression `TC-F01..09` pass qua `./gradlew :core:test`.

---

## PHẦN 4: BẢNG ĐỐI CHIẾU 100% 6 UNIT TEST GỐC

| Unit Test Gốc | Ánh xạ trong `docs/SPEC.md` | Module | Sai số bắt buộc |
| :--- | :--- | :--- | :---: |
| **UT-01** (Qua mốc nửa đêm & $d_{\text{circ}}$) | `TC-F01-01` + `TC-F02-01` | `F01`, `F02` | $\pm 0.01\text{ h}$ |
| **UT-02** (Bẫy điểm mù SRI) | `TC-F04-01` | `F04` | $\pm 0.5$ |
| **UT-03** (Cổng DRS Không bù trừ) | `TC-F07-01` | `F07` | $\pm 0.2$ |
| **UT-04** (Hàm phạt Tập tối Leota) | `TC-F06-01` | `F06` | $\pm 0.5\text{ p}$ |
| **UT-05** (Tối ưu Ngủ bù 7 ngày) | `TC-F05-01` | `F05` | $\pm 5\text{ p}$ |
| **UT-06** (Co giãn Deep Work & Cờ) | `TC-F06-02` (a) + `TC-F03-01` (b) | `F06`, `F03` | $\pm 1$ |
