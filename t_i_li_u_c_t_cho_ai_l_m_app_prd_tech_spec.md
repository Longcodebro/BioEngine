# TÀI LIỆU ĐẶC TẢ KỸ THUẬT & LOGIC HỆ THỐNG (AI-READY SPEC)
**Dự án:** Ứng dụng Quản lý Giấc ngủ, Nhịp sinh học & Hiệu suất Cá nhân (Local-first, không cần đồng hồ thông minh)  
**Mục tiêu tài liệu:** Cung cấp đầy đủ ngữ cảnh khoa học, kiến trúc dữ liệu, công thức toán học và bộ kiểm thử để AI thiết kế, lập trình và kiểm chứng toàn bộ ứng dụng.

---

## 1. Tổng quan Sản phẩm & Triết lý Thiết kế

* **Mục tiêu cốt lõi:** Đánh giá chất lượng giấc ngủ hằng ngày, tính toán nợ ngủ tích lũy, đề xuất lịch ngủ bù khoa học, xếp lịch làm việc sâu (Deep Work) / học tập / vận động theo nhịp sinh học cá nhân, và giám sát thói quen dùng điện thoại để cảnh báo thông minh.
* **Kiến trúc Local-first & Không cần thiết bị đeo (No-Wearable):**
  * 100% dữ liệu lưu trữ cục bộ (SQLite / Room / Realm / CoreData) để bảo vệ quyền riêng tư.
  * Không yêu cầu đồng hồ thông minh (bỏ qua HRV, SpO₂, cảm biến ánh sáng liên tục ban ngày). Thay thế bằng **nhập liệu nhanh (< 20 giây/ngày)** kết hợp **dữ liệu thụ động từ điện thoại** (lịch sử bật/tắt màn hình, UsageStats/ScreenTime, cảm biến ánh sáng buổi tối).
* **Nguyên tắc UX:** Giảm thiểu ma sát nhập liệu (auto-prefill), chống mệt mỏi thông báo (alert fatigue), và tuyệt đối không đưa ra chẩn đoán y khoa.

---

## 2. Cơ sở Khoa học Nền tảng (Dùng cho Logic & Nội dung UI Copy)

AI cần nắm các nguyên lý từ hệ sinh thái tạp chí *Nature* và các mô hình kinh điển sau để giải thích lý do đằng sau mỗi khuyến nghị hiển thị cho người dùng:

1. **Giấc ngủ & Hiệu suất Não bộ (*Nature Reviews Neuroscience* – Krause et al., 2017):** Thiếu ngủ làm suy giảm vỏ não trước trán (tập trung sâu, điều hành) trước khi người dùng tự cảm thấy buồn ngủ.
2. **Độ đều đặn Giấc ngủ – SRI (*Scientific Reports* – Phillips et al., 2017):** Độ lệch giờ ngủ/dậy ảnh hưởng trực tiếp đến hiệu suất học tập và nhịp sinh học, quan trọng ngang tổng số giờ ngủ.
3. **Tốc độ Trả nợ ngủ (*Scientific Reports* – Kitamura et al., 2016):** Mỗi 1 giờ nợ ngủ cần nhiều ngày phục hồi; không thể xóa nợ tức thì bằng 1 đêm ngủ nướng (vì ngủ nướng làm trễ pha nhịp sinh học).
4. **Tương tác Ngủ – Vận động – Tỉnh táo (*Nature Communications* – Vallat et al., 2022):** Sự tỉnh táo buổi sáng phụ thuộc vào tổng thời lượng ngủ, độ đều đặn và mức vận động ngày hôm trước.
5. **Nhịp sinh học & Vận động (*Nature Reviews Endocrinology* – Gabriel & Zierath, 2019):** Tập luyện là tác nhân chỉnh đồng hồ sinh học (*zeitgeber*). Sức mạnh cơ đạt đỉnh vào cuối chiều; tập quá sát giờ ngủ làm trễ giấc ngủ sâu (Leota et al., 2025).
6. **Ghi nhớ & Học tập (*Nature Reviews Neuroscience* – Diekelmann & Born, 2010):** Giấc ngủ sâu (SWS) củng cố trí nhớ khai báo; giấc ngủ REM củng cố kỹ năng và sáng tạo.
7. **Thời gian Màn hình (*Nature Human Behaviour* – Orben & Przybylski, 2019):** Yếu tố gây hại chính không phải tổng thời gian dùng màn hình, mà là **thời điểm sử dụng** (xâm lấn giờ ngủ) và **tính kích thích nhận thức**.
8. **Động học Tỉnh táo & Nợ ngủ:** Dựa trên Mô hình Hai tiến trình (Two-Process Model – Borbély / Ingre 2014) và Mô hình Nợ ngủ Dị cân bằng (UMP – Subramaniyan 2025).

---

## 3. Luồng Trải nghiệm & Thu thập Dữ liệu (< 20 giây/ngày)

1. **Onboarding (Ngày 0):** Khởi tạo `UserState` mặc định. Gắn nhãn *"Đang học nhịp sinh học"* trong 14 ngày đầu.
2. **Check-in Buổi sáng (~10 giây):**
   * App tự động điền sẵn (`auto-prefill`) giờ lên giường (`t_bed_raw`) từ mốc tắt màn hình cuối cùng đêm qua và giờ thức dậy (`t_wake`) từ mốc mở khóa đầu tiên sáng nay.
   * Người dùng vuốt chỉnh nếu sai lệch, chọn 1 chạm **Độ trễ vào giấc (`sol_min`)**: *Ngủ ngay (10p) / Trằn trọc (25p) / Khó ngủ (45p)* (giúp triệt tiêu sai số +45p của dữ liệu tự báo cáo).
   * Chọn 1 chạm **Độ buồn ngủ lúc dậy (`kss_morning`)** từ 1 đến 9.
3. **Trong ngày (~5–10 giây theo sự kiện):**
   * **Phiên Deep Work:** Người dùng bấm hẹn giờ (chọn loại `ANALYTICAL` hoặc `CREATIVE`). App tắt thông báo đẩy và đếm ngầm số lần mở khóa/chuyển app.
   * **Vận động:** Log nhanh thời lượng (phút), giờ kết thúc và độ mệt chủ quan `ex_rpe` (1–10).
   * **Caffeine (Tùy chọn):** 1 chạm chọn mức caffeine tiêu thụ và thời điểm.
4. **Buổi tối (Chạy ngầm 100%):**
   * Từ `t_bed_target - 3h`, app lấy mẫu độ sáng màn hình, trạng thái lọc ánh sáng xanh và cảm biến ánh sáng môi trường mỗi 5 phút khi màn hình bật.
   * Theo dõi thời điểm mở ứng dụng giải trí/mạng xã hội sau `t_bed_target`.
5. **Hàng tuần (Chủ nhật tối):** Tính lại kiểu thời sinh học ($\text{MSF}_{\text{sc}}$), lệch pha xã hội ($\text{SJL}$), cập nhật pha $p$ và rà soát hàng rào an toàn.

---

## 4. Cấu trúc Dữ liệu (I/O Schema & Local State)

### A. `DailyInput` (Dữ liệu đầu vào mỗi ngày)
| Nhóm | Trường (Field) | Kiểu & Miền giá trị | Mô tả |
| :--- | :--- | :--- | :--- |
| **Giấc ngủ** | `t_bed_raw`, `t_wake` | Timestamp (phút) | Giờ lên giường & giờ thức dậy |
| | `sol_min` | Int $\in \{10, 25, 45\}$ hoặc tùy chỉnh | Độ trễ vào giấc (phút) |
| | `kss_morning` | Int $\in [1, 9]$ | Thang buồn ngủ Karolinska lúc dậy |
| | `is_free_day` | Bool | Ngày nghỉ không đặt báo thức |
| **Vận động** | `ex_duration_min`, `ex_end_time` | Int, Timestamp | Thời lượng & giờ kết thúc buổi tập |
| | `ex_rpe` | Int $\in [1, 10]$ | Độ mệt chủ quan (Session-RPE) |
| **Caffeine** | `caf_mg`, `caf_time` | Float, Timestamp | Lượng caffeine (mg) & thời điểm nạp |
| **Deep Work** | `dw_start`, `dw_end`, `dw_type` | Timestamp, Enum | Phiên làm việc sâu (`ANALYTICAL`/`CREATIVE`) |
| **Điện thoại** | `unlock_cnt`, `switch_cnt`, `dist_min` | Int, Int, Float | Số lần mở khóa, chuyển app, phút xao nhãng |
| | `ambient_lux`, `scr_brightness`, `night_filter` | Float, $[0,1]$, Bool | Cảm biến sáng & màn hình 3h trước ngủ |
| | `last_leisure_time`, `reopen_cnt` | Timestamp, Int | Giờ dùng app giải trí cuối cùng & số lần mở lại |

### B. `UserState` (Lưu trữ bền vững, khởi tạo Ngày 0)
* `s_base_mu = 8.0` (giờ), `s_base_var = 0.5625` ($0.75^2$), `n_cal = 0`
* `msf_sc = 3.5` (03:30), `circadian_phase_p = 16.8` (giờ)
* `ump_S = 176.0` (ms), `ump_L = 140.0` (ms), `debt_eff = 0.0` (giờ)
* `ed50_mel = 14.0` (mlux), `notif_fatigue_X = 0.0`

### C. `DailyOutput` (Kết quả tính toán hiển thị lên UI)
* `drs_score` $\in [0, 100]$ và `pillar_scores = [x_sleep, C_align, x_exer, D_hyg]`
* `alertness_curve[96]`: Mảng 96 điểm KSS & Alertness (mỗi 15 phút trong 24h)
* `recovery_plan[7]`: Lịch ngủ bù 7 đêm `(bed_k, wake_k)` + `nap_plan`
* `schedule_blocks`: Khung giờ tối ưu trong ngày + `L_dw`, `B_dw`, `rpe_max`
* `safety_flags`: Tập cờ cảnh báo (`BIFURCATION`, `DATA_DETOX`, `CLINICAL_HINT`)

---

## 5. Bộ 6 Module Công thức Toán học Lõi (Pure Logic Engine)

*(Yêu cầu kiến trúc: Tách biệt hoàn toàn 6 module này thành các hàm thuần túy — pure functions — độc lập với UI để dễ viết Unit Test).*

### Module A: Tiền xử lý Giấc ngủ & Hiệu chuẩn Bayes ($S_{\text{base}}$)
1. **Thời lượng ngủ thực ($\text{TST}$):**
$$t_{\text{sleep}} = t_{\text{bed\_raw}} + \frac{\text{sol\_min}}{60}, \qquad \text{TST} = (t_{\text{wake}} - t_{\text{sleep}}) \bmod 24$$
2. **Cập nhật $S_{\text{base}}$ (Bayes Chuẩn–Chuẩn):** Chỉ cập nhật khi `is_free_day == true` **hoặc** `kss_morning <= 3`. Với $\mu_0 = 8.0$, $\sigma_0^2 = 0.5625$, $\sigma_{\text{obs}}^2 = 0.4225$:
$$\sigma_n^2 = \left(\frac{1}{\sigma_0^2} + \frac{n}{\sigma_{\text{obs}}^2}\right)^{-1}, \qquad \mu_n = \sigma_n^2 \left(\frac{\mu_0}{\sigma_0^2} + \frac{\sum_{i=1}^{n} \text{TST}_i}{\sigma_{\text{obs}}^2}\right), \qquad S_{\text{base}} = \text{clip}(\mu_n,\; 6.5,\; 9.5)$$

### Module B: Động học Tỉnh táo 24h (TPM) & Nợ ngủ Đa ngày (UMP)
**1. Đường cong Tỉnh táo 24h (TPM — Ingre 2014):**  
Hằng số: $ha = 14.3$, $la = 2.4$, $bl = 12.2$, $d = -0.0353$, $g = -0.38136$, $W_c = -5.72$, $W_d = -1.51$, $C_a = 2.5$, $U_m = -0.5$, $U_a = 0.5$.  
Pha nhịp sinh học: $p = \left(16.8 + (\text{MSF}_{\text{sc}} - 3.5)\right) \bmod 24$.

* **Khi ngủ ($t_{as}$ giờ, bắt đầu từ $S_s$):** Đặt $k_{\text{deep}} = 0.80085$, $bt = \frac{bl - S_s}{k_{\text{deep}}}$:
$$S'(S_s, t_{as}) = \begin{cases} ha - (ha - S_s)e^{g \cdot t_{as}}, & S_s \ge bl \\ S_s + k_{\text{deep}}\,t_{as}, & S_s < bl \text{ và } t_{as} \le bt \\ ha - (ha - bl)e^{g(t_{as} - bt)}, & S_s < bl \text{ và } t_{as} > bt \end{cases}$$
* **Khi thức ($t_{aw}$ giờ, bắt đầu từ $S_w$):**
$$S(t_{aw}) = la + (S_w - la)e^{d \cdot t_{aw}}, \qquad W(t_{aw}) = W_c e^{W_d \cdot t_{aw}}$$
$$C(tod) = C_a \cos\!\left(\frac{2\pi}{24}(tod - p)\right), \qquad U(tod) = U_m + U_a \cos\!\left(\frac{2\pi}{12}(tod - p - 3)\right)$$
$$\text{KSS}(t) = \text{clip}\!\left(10.6 - 0.6\,[S(t) + C(t) + U(t) + W(t)],\; 1,\; 9\right), \qquad \text{Alertness}(t) = 100 \times \frac{9 - \text{KSS}(t)}{8}$$

**2. Nợ ngủ Dị cân bằng (UMP — Subramaniyan 2025):**  
Hằng số: $U = 497$, $\tau_w = 23.0\text{ h}$, $\tau_s = 4.0\text{ h}$, $\tau_{LA} = 168.0\text{ h}$, $L_{\min} = -54.67$.
* **Đoạn thức ($\Delta t$ giờ):**
$$L_{\text{new}} = \max\!\left[U - (U - L_0)e^{-\Delta t/\tau_{LA}},\; L_{\min}\right], \qquad S_{\text{new}} = U - (U - S_0)e^{-\Delta t/\tau_w}$$
* **Đoạn ngủ ($\Delta t$ giờ):**
$$L_{\text{new}} = \max\!\left[-2U + (2U + L_0)e^{-\Delta t/\tau_{LA}},\; L_{\min}\right]$$
$$S_{\text{new}} = -2U + (2U + S_0)e^{-\Delta t/\tau_s} + (2U + L_0)\frac{\tau_{LA}}{\tau_{LA} - \tau_s}\left(e^{-\Delta t/\tau_{LA}} - e^{-\Delta t/\tau_s}\right)$$
* **Caffeine (tùy chọn, liều $c$ mg lúc $t_0$):**
$$g_{PD}(t,c) = \left[1 + 0.004 c \cdot \frac{2.06}{2.06 - 0.139}\left(e^{-0.139(t-t_0)} - e^{-2.06(t-t_0)}\right)\right]^{-1}$$
* **Nợ ngủ hữu hiệu & Trụ cột Giấc ngủ ($x_{\text{sleep}}$):**
$$D_t = \max\!\left(0,\;\; \text{clip}\!\left(0.85\,D_{t-1} + (S_{\text{base}} - \text{TST}_t),\; 0,\; 15\right)\right)$$
$$x_{\text{sleep}} = \text{clip}\!\left(100 - 87.5\,\max\!\left(0,\; \frac{S_{\text{base}} - \text{TST}_t}{S_{\text{base}}}\right) - 6.5\,D_t - 0.12\,\max(0,\; L_{\text{new}} + 22),\;\; 0,\;\; 100\right)$$
* **Cờ phân nhánh:** Nếu thức liên tục $> 20.2\text{ h}$ hoặc $\text{TST} < 3.8\text{ h}$ $\rightarrow$ bật `BIFURCATION`.

### Module C: Nhịp sinh học & Độ đều đặn (SRI + $\text{MSF}_{\text{sc}}$ + SJL)
Mảng nhị phân $s_{i,j} \in \{0, 1\}$ trên $M = 1440$ phút/ngày (cửa sổ $N = 7$ hoặc $14$ ngày). Khoảng cách vòng: $d_{\text{circ}}(a,b) = \min(|a-b|,\; 24 - |a-b|)$.
$$\text{SRI} = -100 + \frac{200}{M(N - 1)} \sum_{j=1}^{M} \sum_{i=1}^{N-1} \delta(s_{i,j}, s_{i+1,j})$$
$$SD_{\text{week}} = \frac{SD_w \cdot WD + SD_f \cdot (7 - WD)}{7}, \qquad \text{MSW} = \left(SO_w + \frac{SD_w}{2}\right) \bmod 24, \qquad \text{MSF} = \left(SO_f + \frac{SD_f}{2}\right) \bmod 24$$
$$\text{MSF}_{\text{sc}} = \begin{cases} \text{MSF}, & SD_f \le SD_w \\ \left(\text{MSF} - \dfrac{SD_f - SD_{\text{week}}}{2}\right) \bmod 24, & SD_f > SD_w \end{cases}, \qquad \text{SJL} = d_{\text{circ}}(\text{MSF}, \text{MSW})$$
$$C_{\text{align}} = \min\!\left(\text{clip}(\text{SRI},\; 0,\; 100),\;\; 100 \cdot \exp\!\left(-0.35\,\max(0,\; \text{SJL} - 0.5)^{1.5}\right)\right)$$

### Module D: Tối ưu hóa Lịch Ngủ bù 7 ngày & Ngủ trưa Chiến lược
Với $D_0 = D_t$, hiệu suất $\eta = 0.70$, biến quyết định mỗi đêm $k \in \{1..7\}$ là đẩy ngủ sớm $a_k$ và dậy muộn $w_k$:
$$\min_{\mathbf{a}, \mathbf{w}} \; J(\mathbf{a}, \mathbf{w}) = \sum_{k=1}^{7} \left[ 2.5 D_k^2 + 15.0 w_k^2 + 2.0 a_k^2 + 4.0\left(\frac{w_k - a_k}{2}\right)^2 \right] + 10.0 D_7^2$$
Ràng buộc: $D_k = \max(0,\; D_{k-1} - 0.70(a_k + w_k))$, $0 \le a_k \le 1.5$, $0 \le w_k \le 0.75$, $a_k + w_k \le 1.75$.  
*(Cài đặt: Dùng thuật toán Projected Coordinate Descent 30 vòng lặp trên 14 biến; không cần thư viện giải tối ưu bên ngoài).*

* **Luật Ngủ trưa (`nap_plan`):** Bật khi $D_t \ge 2.0\text{ h}$ hoặc $\text{KSS}_{\text{dự báo}}$ lúc $T_{\text{wake}} + 7\text{ h} \ge 6.0$. Khung giờ: $[T_{\text{wake}} + 6.5\text{ h},\; \min(T_{\text{wake}} + 8.5\text{ h},\; t_{\text{bed},1} - 7.0\text{ h})]$. Thời lượng: $20$ phút mặc định ($90$ phút chỉ khi $D_t \ge 5.0\text{ h}$ và `is_free_day == true`).

### Module E: Xếp lịch 24h & Vận động (Session-RPE)
1. **Neo khung giờ theo $\text{MSF}_{\text{sc}}$ và $S_{\text{base}}$:**
$$T_{\text{wake}} = (\text{MSF}_{\text{sc}} + 0.5\,S_{\text{base}}) \bmod 24, \qquad T_{\text{bed}} = (\text{MSF}_{\text{sc}} - 0.5\,S_{\text{base}}) \bmod 24$$
   * Khởi động & Ánh sáng: $[T_{\text{wake}},\; T_{\text{wake}} + 1.5\text{ h}]$
   * Peak 1 (Deep Work Phân tích): $[T_{\text{wake}} + 2.0\text{ h},\; T_{\text{wake}} + 5.0\text{ h}]$
   * Vùng trũng sinh học (Shallow Work / Nap): $[T_{\text{wake}} + 6.5\text{ h},\; T_{\text{wake}} + 8.5\text{ h}]$
   * Peak Thể chất (Vận động): $[T_{\text{wake}} + 8.5\text{ h},\; T_{\text{bed}} - B_{\min}]$
   * Off-Peak (Sáng tạo / Ôn nhẹ): $[T_{\text{wake}} + 9.0\text{ h},\; T_{\text{bed}} - 2.0\text{ h}]$
   * Wind-down: $[T_{\text{bed}} - 2.0\text{ h},\; T_{\text{bed}}]$

2. **Co giãn khối Deep Work & Trần Vận động:**
$$L_{\text{DW}}(D_t) = \text{clip}\!\left(90\,e^{-0.10 D_t},\; 35,\; 90\right)\text{ phút}, \qquad B_{\text{DW}}(D_t) = \text{clip}\!\left(15 + 1.5 D_t,\; 15,\; 25\right)\text{ phút}$$
$$\text{RPE}_{\max}(D_t) = \text{clip}\!\left(10.0\,(1 - 0.055 D_t),\; 5.0,\; 9.5\right)$$

3. **Hàm phạt Tập tối (Leota 2025) & Trụ cột Vận động ($x_{\text{exer}}$):**
   * Ánh xạ RPE $\rightarrow S_{\text{norm}}$: $1\text{--}3 \rightarrow 0.25$; $4\text{--}6 \rightarrow 0.50$; $7\text{--}8 \rightarrow 0.75$; $9\text{--}10 \rightarrow 1.00$.
   * Với $\Delta t = t_{\text{bed,hab}} - t_{\text{ex\_end}}$ (giờ):
$$B_{\min} = 1.0 + 3.0\,S_{\text{norm}}^{1.5}\text{ (giờ)}, \qquad \Delta\text{SOL} = 21.75\,S_{\text{norm}}^{1.5}\,\left[\max(0,\; 4.0 - \Delta t)\right]^{0.727}\text{ (phút)}$$
   * Tính $\text{Load} = \text{ex\_duration\_min} \times \text{ex\_rpe}$. Điểm nền $x_{\text{base}} = 85 + 15 \cdot \min\!\left(1, \frac{\text{Load}-120}{280}\right)$ nếu $\text{Load} \ge 120$; ngược lại $65$ (hoặc $80$ nếu $D_t \ge 4.0$).
$$x_{\text{exer}} = \text{clip}\!\left(x_{\text{base}} - 0.8\,\Delta\text{SOL} - 12\,\max(0,\; \text{ex\_rpe} - \text{RPE}_{\max}(D_t)),\; 0,\; 100\right)$$

### Module F: Điện thoại 3 Kênh & Chỉ số Sẵn sàng Không Bù trừ (DRS)
1. **Phân mảnh Chú ý (Deep Work):**
$$\text{AFI}_h = 100\left(1 - \exp\!\left[-(0.18\,N_{\text{unlock},h} + 0.08\,N_{\text{switch},h})\right]\right), \qquad E_{\text{DW}} = \max\!\left(0,\;\; T_{\text{sess}} - T_{\text{dist}} - \sum_{m=1}^{N_{\text{int}}} \min(\Delta t_m,\; 15)\right)$$
2. **Quang sinh học buổi tối (3h trước `t_bed_target`):** $k_{\text{CCT}} = 0.25$ (bật lọc ấm) hoặc $1.0$ (tắt), $c_{\text{amb}} = 0.7$, $\text{ED}_{50} = 14.0$:
$$E_{\text{mel}}(t) = c_{\text{amb}} E_{\text{amb}}(t) + \mathbb{I}_{\text{scr\_on}}(t) \cdot 45 \cdot B_{\text{scr}}(t) \cdot k_{\text{CCT}}(t), \qquad M_{\text{supp}}(t) = \frac{100}{1 + \left(\dfrac{\text{ED}_{50}}{\max(E_{\text{mel}}(t), 10^{-3})}\right)^{1.5}}$$
3. **Trì hoãn Giờ đi ngủ & Điểm Vệ sinh Số ($D_{\text{hyg}}$):**
$$\text{BPI}_d = \max(0,\; t_{\text{last\_leisure}} - t_{\text{bed,target}}) \cdot (1 + 0.15\,N_{\text{reopen}})$$
$$D_{\text{hyg}} = 100 - \text{clip}\!\left(0.35\,\overline{\text{AFI}}_{\text{work}} + 0.35\,\overline{M}_{\text{supp,3h}} + 0.30\,\min(100,\; 1.25\,\text{BPI}_d),\; 0,\; 100\right)$$
4. **Chỉ số Sẵn sàng Hàng ngày (DRS):** Với $x = [x_{\text{sleep}},\; C_{\text{align}},\; x_{\text{exer}},\; D_{\text{hyg}}]$, $w = [0.35,\; 0.25,\; 0.20,\; 0.20]$:
$$\mu_w = \sum_{j=1}^{4} w_j x_j, \qquad \sigma_w^2 = \sum_{j=1}^{4} w_j (x_j - \mu_w)^2, \qquad \text{WAMPI}^- = \max\!\left(0,\; \mu_w - \frac{\sigma_w^2}{\max(\mu_w, 10^{-6})}\right)$$
$$G(x_{\text{sleep}}) = 0.50 + \frac{0.50}{1 + \exp(-0.12\,(x_{\text{sleep}} - 45))}, \qquad \text{DRS} = \text{WAMPI}^- \times G(x_{\text{sleep}})$$

---

## 6. Hệ thống Thông báo (JITAI) & Hàng rào An toàn

* **3 Lô thông báo cố định (không tính vào giới hạn JITAI):**
  1. *Sáng ($T_{\text{wake}} + 30\text{ p}$):* Điểm DRS, giờ Peak 1, độ dài khối $L_{\text{DW}}$.
  2. *Đầu chiều ($T_{\text{wake}} + 6\text{ h}$):* Nhắc đi bộ sau ăn + gợi ý ngủ trưa (nếu đủ điều kiện).
  3. *Tối ($t_{\text{bed,target}} - 90\text{ p}$):* Giờ lên giường tối nay (đã tính ngủ bù) + nhắc giảm sáng.
* **Cảnh báo JITAI thời gian thực (Tối đa 2 lần/ngày):**
  * Biến mệt mỏi thông báo: $X_t = 0.95 X_{t-1} + \mathbb{I}_{E_t}$. Tạm ngưng JITAI khi $X_t > 2.5$ hoặc đang trong phiên Deep Work.
  * *Xâm lấn giấc ngủ:* Kích hoạt khi $t > t_{\text{bed,target}} + 15\text{ p}$ và đang dùng app giải trí $> 10\text{ p}$.
  * *Ngồi tĩnh tại:* Kích hoạt khi màn hình bật liên tục $> 60\text{ p}$ ngoài phiên Deep Work.
* **Hàng rào An toàn & Phi chẩn đoán:**
  * `DATA_DETOX` (Chống orthosomnia): Bật khi mở màn hình điểm ngủ $> 5$ lần/ngày kết hợp `sol_min >= 45` kéo dài $> 14$ ngày $\rightarrow$ ẩn điểm DRS số tuyệt đối, chỉ hiện gợi ý hành vi.
  * `CLINICAL_HINT`: Bật khi `sol_min >= 45` kéo dài $\ge 3$ đêm/tuần trong 3 tuần, hoặc ngủ $\ge 7.5\text{ h}$ đều đặn 14 ngày nhưng `kss_morning >= 7` liên tục $\rightarrow$ mở bảng tự kiểm tra tham khảo (ISI / ESS / STOP-Bang), tuyệt đối không chẩn đoán bệnh.

---

## 7. Bộ 6 Kiểm thử Đơn vị Bắt buộc (Unit Tests)

AI phải viết và chạy pass 100% 6 bài test sau trước khi ghép nối giao diện:

| Test ID | Kịch bản kiểm thử | Đầu vào (Input) | Kết quả kỳ vọng (Expected Output) | Sai số |
| :--- | :--- | :--- | :--- | :---: |
| **UT-01** | **Qua mốc nửa đêm & $d_{\text{circ}}$** | `t_bed_raw = 23:45`, `sol = 25p`, `t_wake = 07:10`; $d_{\text{circ}}(23.5, 0.5)$ | `t_sleep = 00:10`, $\text{TST} = 7.00\text{ h}$, $d_{\text{circ}} = 1.00\text{ h}$ | $\pm 0.01\text{ h}$ |
| **UT-02** | **Bẫy điểm mù SRI** | T2–T6 ngủ `00:00–06:00`; T7–CN ngủ `01:00–10:30` | $\text{SRI} \approx 92.4$, $\text{SJL} = 2.75\text{ h}$, $C_{\text{align}} \approx 30.7$ | $\pm 0.5$ |
| **UT-03** | **Cổng DRS Không bù trừ** | $x = [20,\; 80,\; 90,\; 95]$, $w = [0.35, 0.25, 0.20, 0.20]$ | $\mu_w = 64.0$, $\text{WAMPI}^- \approx 47.3$, $G(20) \approx 0.524$, $\text{DRS} \approx 24.8$ | $\pm 0.2$ |
| **UT-04** | **Hàm phạt Tập tối (Leota)** | (a) $\text{RPE}=9$ ($S_{\text{norm}}=1.0$), $\Delta t = 2.0\text{ h}$; (b) $\Delta t = 4.0\text{ h}$ | (a) $B_{\min}=4.0\text{ h}$, $\Delta\text{SOL} \approx 36.0\text{ p}$; (b) $\Delta\text{SOL} = 0.0\text{ p}$ | $\pm 0.5\text{ p}$ |
| **UT-05** | **Tối ưu Ngủ bù 7 ngày** | $D_0 = 3.0\text{ h}$, lịch nền `23:00–07:00`, $a_{\max}=1.5, w_{\max}=0.75$ | Đêm 1: ngủ sớm `~85p` (`21:35`), dậy muộn `~20p` (`07:20`), $D_1 \approx 1.77\text{ h}$ | $\pm 5\text{ p}$ |
| **UT-06** | **Co giãn Deep Work & Cờ** | (a) $D_t = 4.0\text{ h}$; (b) Đêm qua $\text{TST} = 3.5\text{ h}$ | (a) $L_{\text{DW}} \approx 60\text{ p}$, $B_{\text{DW}} = 21\text{ p}$, $\text{RPE}_{\max} = 7.8$; (b) Bật `BIFURCATION` | $\pm 1$ |

---

## 8. Hướng dẫn Triển khai cho AI Lập trình

1. **Thứ tự xây dựng:** Tạo tầng `core/math_engine` (6 module trên) $\rightarrow$ Viết và chạy pass 6 Unit Test $\rightarrow$ Tạo tầng `data/local_db` (SQLite) $\rightarrow$ Tạo tầng `services/sensors` (UsageStats / ScreenTime / Ambient Light) $\rightarrow$ Xây dựng UI.
2. **Xử lý múi giờ & mốc nửa đêm:** Luôn quy đổi thời gian trong ngày về phút từ nửa đêm $[0, 1440)$ hoặc giờ thực $[0.0, 24.0)$ và dùng phép toán modulo vòng tròn $d_{\text{circ}}$ cho mọi phép trừ giờ giấc ngủ.
3. **Ngôn ngữ hiển thị (UX Copy):** Không dùng giọng điệu phán xét khi người dùng dùng điện thoại nhiều; luôn diễn đạt theo hướng hệ quả sinh học trực quan (ví dụ: *"Ngủ muộn thêm 30 phút sẽ làm giảm đỉnh tập trung sáng mai"*).