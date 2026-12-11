package com.bioengine.core.engine

enum class ScreeningToolType {
    ISI,
    ESS,
    STOP_BANG
}

data class ScreeningQuestion(
    val index: Int,
    val prompt: String,
    val options: List<String>
)

data class ScreeningResult(
    val tool: ScreeningToolType,
    val totalScore: Int,
    val maxScore: Int,
    val referenceBand: String,
    val nonDiagnosticNotice: String
)

/**
 * Offline non-diagnostic reference self-assessment tools (ISI / ESS / STOP-Bang)
 * surfaced when CLINICAL_HINT is active.
 */
object ScreeningAssessments {
    const val NON_DIAGNOSTIC_DISCLAIMER: String =
        "Công cụ này chỉ mang tính tham khảo tự theo dõi, KHÔNG phải chẩn đoán y khoa. " +
            "Nếu khó ngủ hoặc buồn ngủ ban ngày kéo dài ảnh hưởng đến sinh hoạt, bạn nên trao đổi với bác sĩ hoặc chuyên gia giấc ngủ."

    private val isiOptions = listOf("0 — Không", "1 — Nhẹ", "2 — Trung bình", "3 — Nặng", "4 — Rất nặng")
    private val essOptions = listOf("0 — Không bao giờ", "1 — Ít khả năng", "2 — Trung bình", "3 — Rất dễ ngủ gật")
    private val yesNoOptions = listOf("Không (0)", "Có (1)")

    val isiQuestions: List<ScreeningQuestion> = listOf(
        ScreeningQuestion(0, "Mức độ khó đi vào giấc ngủ trong 2 tuần qua", isiOptions),
        ScreeningQuestion(1, "Mức độ khó duy trì giấc ngủ (thức giấc giữa đêm)", isiOptions),
        ScreeningQuestion(2, "Vấn đề thức dậy quá sớm không ngủ lại được", isiOptions),
        ScreeningQuestion(3, "Mức độ không hài lòng với giấc ngủ hiện tại", isiOptions),
        ScreeningQuestion(4, "Mức độ giấc ngủ ảnh hưởng đến sinh hoạt ban ngày", isiOptions),
        ScreeningQuestion(5, "Mức độ người khác nhận thấy vấn đề giấc ngủ của bạn", isiOptions),
        ScreeningQuestion(6, "Mức độ lo lắng về giấc ngủ hiện tại", isiOptions)
    )

    val essQuestions: List<ScreeningQuestion> = listOf(
        ScreeningQuestion(0, "Khả năng ngủ gật khi ngồi đọc sách", essOptions),
        ScreeningQuestion(1, "Khả năng ngủ gật khi xem TV", essOptions),
        ScreeningQuestion(2, "Khả năng ngủ gật khi ngồi yên nơi công cộng (họp, rạp)", essOptions),
        ScreeningQuestion(3, "Khả năng ngủ gật khi ngồi trên xe 1 giờ liên tục (không lái)", essOptions),
        ScreeningQuestion(4, "Khả năng ngủ gật khi nằm nghỉ buổi chiều", essOptions),
        ScreeningQuestion(5, "Khả năng ngủ gật khi ngồi trò chuyện cùng ai đó", essOptions),
        ScreeningQuestion(6, "Khả năng ngủ gật khi ngồi yên sau bữa trưa (không rượu bia)", essOptions),
        ScreeningQuestion(7, "Khả năng ngủ gật khi xe dừng chờ đèn đỏ vài phút", essOptions)
    )

    val stopBangQuestions: List<ScreeningQuestion> = listOf(
        ScreeningQuestion(0, "Ngáy to (nghe thấy qua cửa đóng hoặc người nằm cạnh nhắc)", yesNoOptions),
        ScreeningQuestion(1, "Thường xuyên cảm thấy mệt mỏi, uể oải hoặc buồn ngủ ban ngày", yesNoOptions),
        ScreeningQuestion(2, "Có ai từng quan sát thấy bạn ngưng thở hoặc thở hổn hển lúc ngủ", yesNoOptions),
        ScreeningQuestion(3, "Hiện đang có hoặc đang theo dõi huyết áp cao", yesNoOptions),
        ScreeningQuestion(4, "Chỉ số BMI lớn hơn 35 kg/m²", yesNoOptions),
        ScreeningQuestion(5, "Độ tuổi trên 50", yesNoOptions),
        ScreeningQuestion(6, "Chu vi vòng cổ lớn (trên 40 cm)", yesNoOptions),
        ScreeningQuestion(7, "Giới tính nam", yesNoOptions)
    )

    fun scoreIsi(answers: List<Int>): ScreeningResult {
        val total = answers.take(7).sumOf { it.coerceIn(0, 4) }
        val band = when (total) {
            in 0..7 -> "Mức tham khảo thấp (0–7)"
            in 8..14 -> "Mức tham khảo dưới ngưỡng chú ý (8–14)"
            in 15..21 -> "Mức tham khảo trung bình — nên theo dõi cùng chuyên gia (15–21)"
            else -> "Mức tham khảo cao — khuyến nghị trao đổi sớm với bác sĩ giấc ngủ (22–28)"
        }
        return ScreeningResult(ScreeningToolType.ISI, total, 28, band, NON_DIAGNOSTIC_DISCLAIMER)
    }

    fun scoreEss(answers: List<Int>): ScreeningResult {
        val total = answers.take(8).sumOf { it.coerceIn(0, 3) }
        val band = when (total) {
            in 0..10 -> "Mức buồn ngủ ban ngày trong phạm vi thường gặp (0–10)"
            in 11..15 -> "Mức buồn ngủ ban ngày đáng chú ý — nên rà soát thêm (11–15)"
            else -> "Mức buồn ngủ ban ngày cao — khuyến nghị trao đổi với bác sĩ chuyên khoa (16–24)"
        }
        return ScreeningResult(ScreeningToolType.ESS, total, 24, band, NON_DIAGNOSTIC_DISCLAIMER)
    }

    fun scoreStopBang(answers: List<Boolean>): ScreeningResult {
        val total = answers.take(8).count { it }
        val band = when (total) {
            in 0..2 -> "Số yếu tố tham khảo thấp (0–2)"
            in 3..4 -> "Số yếu tố tham khảo trung bình — có thể trao đổi thêm khi khám định kỳ (3–4)"
            else -> "Nhiều yếu tố tham khảo — khuyến nghị trao đổi với bác sĩ chuyên khoa giấc ngủ (5–8)"
        }
        return ScreeningResult(ScreeningToolType.STOP_BANG, total, 8, band, NON_DIAGNOSTIC_DISCLAIMER)
    }
}
