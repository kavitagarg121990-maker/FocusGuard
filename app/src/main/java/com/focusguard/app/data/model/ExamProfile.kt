package com.focusguard.app.data.model

/**
 * Exam-specific visual themes, statistics, and student-studying animation types.
 */
enum class ExamAnimType {
    NEET_MEDICAL,
    IIT_JEE_ENGINEERING,
    UPSC_CIVIL_SERVICES,
    CLASS_10_BOARDS,
    CLASS_12_BOARDS,
    BANKING_SSC,
    GATE_CAT,
    CODING_TECH,
    GENERAL_STUDY
}

data class ExamProfile(
    val id: String,
    val displayName: String,
    val shortTitle: String,
    val aspirantCount: Int,
    val aspirantFormatted: String,
    val seatsFormatted: String,
    val selectionPercent: String,
    val selectionRatio: Float,
    val funnelHeadline: String,
    val seatsHeadline: String,
    val studySceneLabel: String,
    val studySceneSubtitle: String,
    val animType: ExamAnimType,
    val defaultKeywords: List<String>
)

object ExamCatalog {

    val allExams: List<ExamProfile> = listOf(
        ExamProfile(
            id = "UPSC",
            displayName = "UPSC",
            shortTitle = "UPSC CSE",
            aspirantCount = 1340000,
            aspirantFormatted = "13,40,000",
            seatsFormatted = "1,005",
            selectionPercent = "0.1%",
            selectionRatio = 0.008f,
            funnelHeadline = "students applied for UPSC CSE this year",
            seatsHeadline = "final UPSC IAS / IPS / IFS vacancies",
            studySceneLabel = "LBSNAA Mission Mode",
            studySceneSubtitle = "Polity, Current Affairs & Answer Writing",
            animType = ExamAnimType.UPSC_CIVIL_SERVICES,
            defaultKeywords = listOf("upsc", "drishti", "studyiq", "vision ias", "polity", "laxmikanth", "editorial", "ncert")
        ),
        ExamProfile(
            id = "NEET",
            displayName = "NEET",
            shortTitle = "NEET UG",
            aspirantCount = 2406079,
            aspirantFormatted = "24,06,079",
            seatsFormatted = "64,121",
            selectionPercent = "2.7%",
            selectionRatio = 0.027f,
            funnelHeadline = "students took the NEET exam this year",
            seatsHeadline = "government MBBS seats across India",
            studySceneLabel = "Future Doctor Desk",
            studySceneSubtitle = "Biology NCERT, Organic Chem & Physics",
            animType = ExamAnimType.NEET_MEDICAL,
            defaultKeywords = listOf("neet", "physics wallah", "pw", "allen", "aakash", "biology", "ncert", "botany", "zoology")
        ),
        ExamProfile(
            id = "IIT JEE",
            displayName = "IIT JEE",
            shortTitle = "IIT JEE",
            aspirantCount = 1415110,
            aspirantFormatted = "14,15,110",
            seatsFormatted = "17,740",
            selectionPercent = "1.3%",
            selectionRatio = 0.013f,
            funnelHeadline = "aspirants competed in IIT JEE this year",
            seatsHeadline = "B.Tech seats across all 23 IITs",
            studySceneLabel = "IIT Problem Solver",
            studySceneSubtitle = "Mechanics, Calculus & Mock PYQs",
            animType = ExamAnimType.IIT_JEE_ENGINEERING,
            defaultKeywords = listOf("jee", "iit", "physics wallah", "pw", "mohit tyagi", "unacademy", "calculus", "mechanics")
        ),
        ExamProfile(
            id = "Class 10",
            displayName = "Class 10",
            shortTitle = "Class 10 Boards",
            aspirantCount = 2238827,
            aspirantFormatted = "22,38,827",
            seatsFormatted = "1,12,000",
            selectionPercent = "5%",
            selectionRatio = 0.05f,
            funnelHeadline = "students appeared for Class 10 boards",
            seatsHeadline = "students scoring 95%+ distinction",
            studySceneLabel = "95%+ Topper Track",
            studySceneSubtitle = "Maths, Science NCERT & Sample Papers",
            animType = ExamAnimType.CLASS_10_BOARDS,
            defaultKeywords = listOf("class 10", "cbse", "ncert", "magnet brains", "shobhit nirwan", "science", "maths")
        ),
        ExamProfile(
            id = "Class 12",
            displayName = "Class 12",
            shortTitle = "Class 12 Boards",
            aspirantCount = 1768968,
            aspirantFormatted = "17,68,968",
            seatsFormatted = "88,450",
            selectionPercent = "5%",
            selectionRatio = 0.05f,
            funnelHeadline = "students took Class 12 board exams",
            seatsHeadline = "top-5% merit & CUET dream seats",
            studySceneLabel = "Board + CUET Sprint",
            studySceneSubtitle = "Derivations, Chemistry & Case Studies",
            animType = ExamAnimType.CLASS_12_BOARDS,
            defaultKeywords = listOf("class 12", "cbse", "ncert", "cuet", "physics", "chemistry", "maths", "biology")
        ),
        ExamProfile(
            id = "Banking & SSC",
            displayName = "Banking & SSC",
            shortTitle = "SSC / Banking",
            aspirantCount = 3250000,
            aspirantFormatted = "32,50,000",
            seatsFormatted = "18,500",
            selectionPercent = "0.6%",
            selectionRatio = 0.01f,
            funnelHeadline = "aspirants applied for SSC & Banking",
            seatsHeadline = "final merit selection posts",
            studySceneLabel = "Speed & Accuracy Drill",
            studySceneSubtitle = "Quant Shortcuts, Reasoning & English",
            animType = ExamAnimType.BANKING_SSC,
            defaultKeywords = listOf("ssc", "banking", "ibps", "sbi", "quant", "reasoning", "adda247", "rbe")
        ),
        ExamProfile(
            id = "GATE / CAT",
            displayName = "GATE / CAT",
            shortTitle = "GATE / CAT",
            aspirantCount = 980000,
            aspirantFormatted = "9,80,000",
            seatsFormatted = "14,500",
            selectionPercent = "1.5%",
            selectionRatio = 0.015f,
            funnelHeadline = "candidates appeared for GATE & CAT",
            seatsHeadline = "99%ile+ IIM & PSU / IIT M.Tech admits",
            studySceneLabel = "99.9%ile Deep Focus",
            studySceneSubtitle = "DILR, Core Engineering & Test Series",
            animType = ExamAnimType.GATE_CAT,
            defaultKeywords = listOf("gate", "cat", "iim", "nptel", "dilr", "aptitude", "algorithms", "gate wallah")
        ),
        ExamProfile(
            id = "College / Coding",
            displayName = "College / Coding",
            shortTitle = "Coding & Tech",
            aspirantCount = 1600000,
            aspirantFormatted = "16,00,000",
            seatsFormatted = "48,000",
            selectionPercent = "3%",
            selectionRatio = 0.03f,
            funnelHeadline = "tech grads competed for top roles",
            seatsHeadline = "high-impact product & research offers",
            studySceneLabel = "Deep Code Flow",
            studySceneSubtitle = "DSA, System Design & Building Projects",
            animType = ExamAnimType.CODING_TECH,
            defaultKeywords = listOf("coding", "dsa", "system design", "kotlin", "android", "python", "mit", "stanford", "tutorial")
        )
    )

    val generalProfile = ExamProfile(
        id = "General",
        displayName = "Deep Focus",
        shortTitle = "Personal Focus",
        aspirantCount = 1000000,
        aspirantFormatted = "4+ hours",
        seatsFormatted = "1,460 hrs/yr",
        selectionPercent = "Top 4%",
        selectionRatio = 0.04f,
        funnelHeadline = "wasted daily by distracted phone habits",
        seatsHeadline = "reclaimed for reading, skills & peace",
        studySceneLabel = "Calm Reading Desk",
        studySceneSubtitle = "Mindful Deep Work & Zero Doom-Scrolling",
        animType = ExamAnimType.GENERAL_STUDY,
        defaultKeywords = listOf("lecture", "tutorial", "course", "documentary", "khan academy", "study")
    )

    fun resolve(examName: String?, isPreparingExam: Boolean = true): ExamProfile {
        if (!isPreparingExam || examName.isNullOrBlank()) return generalProfile
        val q = examName.trim().lowercase()
        return allExams.firstOrNull {
            q == it.id.lowercase() || q.contains(it.id.lowercase()) || it.displayName.lowercase().contains(q)
        } ?: when {
            q.contains("12") -> allExams.first { it.id == "Class 12" }
            q.contains("10") -> allExams.first { it.id == "Class 10" }
            q.contains("jee") -> allExams.first { it.id == "IIT JEE" }
            q.contains("neet") -> allExams.first { it.id == "NEET" }
            q.contains("upsc") -> allExams.first { it.id == "UPSC" }
            q.contains("bank") || q.contains("ssc") -> allExams.first { it.id == "Banking & SSC" }
            q.contains("gate") || q.contains("cat") -> allExams.first { it.id == "GATE / CAT" }
            q.contains("cod") || q.contains("college") -> allExams.first { it.id == "College / Coding" }
            else -> generalProfile.copy(
                id = examName,
                displayName = examName,
                shortTitle = examName,
                funnelHeadline = "students are competing in $examName this year"
            )
        }
    }
}
