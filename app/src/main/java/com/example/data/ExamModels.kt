package com.example.data

import androidx.annotation.StringRes
import com.example.R

enum class ExamType(
    val id: String,
    val shortLabel: String,
    val fullLabel: String
) {
    TYT("TYT", "TYT", "Temel Yeterlilik Testi"),
    AYT("AYT", "AYT", "Alan Yeterlilik Testi");

    companion object {
        fun fromId(id: String): ExamType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TYT
    }
}

enum class SubjectKey(
    val id: String,
    @StringRes val labelRes: Int,
    val displayName: String,
    val shortCode: String
) {
    TURKCE("turkce", R.string.subject_turkce, "Türkçe", "TR"),
    MATEMATIK("matematik", R.string.subject_matematik, "Matematik", "MAT"),
    FIZIK("fizik", R.string.subject_fizik, "Fizik", "FİZ"),
    KIMYA("kimya", R.string.subject_kimya, "Kimya", "KİM"),
    BIYOLOJI("biyoloji", R.string.subject_biyoloji, "Biyoloji", "BİY");

    companion object {
        fun fromId(id: String): SubjectKey =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MATEMATIK
    }
}

data class SubjectCatalogItem(
    val examType: ExamType,
    val subject: SubjectKey,
    val subtitle: String,
    val suggestedTopics: List<String>
)

object YksCatalog {
    val tytSubjects: List<SubjectCatalogItem> = listOf(
        SubjectCatalogItem(
            examType = ExamType.TYT,
            subject = SubjectKey.TURKCE,
            subtitle = "Paragraf, Dil Bilgisi, Anlam",
            suggestedTopics = listOf(
                "Paragraf",
                "Sözcükte Anlam",
                "Cümlede Anlam",
                "Ses Bilgisi",
                "Yazım Kuralları",
                "Noktalama İşaretleri",
                "Sözcük Türleri",
                "Cümlenin Ögeleri",
                "Anlatım Bozukluğu"
            )
        ),
        SubjectCatalogItem(
            examType = ExamType.TYT,
            subject = SubjectKey.MATEMATIK,
            subtitle = "Sayılar, Problemler, Geometri",
            suggestedTopics = listOf(
                "Temel Kavramlar",
                "Bölünebilme",
                "Üslü Sayılar",
                "Köklü Sayılar",
                "Oran Orantı",
                "Problemler",
                "Kümeler",
                "Fonksiyonlar",
                "Permütasyon / Olasılık",
                "Üçgenler",
                "Çokgenler ve Çember"
            )
        ),
        SubjectCatalogItem(
            examType = ExamType.TYT,
            subject = SubjectKey.FIZIK,
            subtitle = "Hareket, Optik, Elektrik",
            suggestedTopics = listOf(
                "Madde ve Özellikleri",
                "Hareket ve Kuvvet",
                "İş, Güç ve Enerji",
                "Isı ve Sıcaklık",
                "Basınç ve Kaldırma Kuvveti",
                "Elektrostatik",
                "Elektrik Devreleri",
                "Dalgalar",
                "Optik"
            )
        ),
        SubjectCatalogItem(
            examType = ExamType.TYT,
            subject = SubjectKey.KIMYA,
            subtitle = "Atom, Bağlar, Karışımlar",
            suggestedTopics = listOf(
                "Atom ve Periyodik Sistem",
                "Kimyasal Türler Arası Etkileşim",
                "Maddenin Halleri",
                "Mol Kavramı",
                "Kimyasal Tepkimeler",
                "Karışımlar",
                "Asit, Baz ve Tuzlar",
                "Kimya Her Yerde"
            )
        ),
        SubjectCatalogItem(
            examType = ExamType.TYT,
            subject = SubjectKey.BIYOLOJI,
            subtitle = "Hücre, Kalıtım, Ekoloji",
            suggestedTopics = listOf(
                "Canlıların Temel Bileşenleri",
                "Hücre ve Organeller",
                "Canlıların Sınıflandırılması",
                "Hücre Bölünmeleri",
                "Kalıtım",
                "Ekosistem Ekolojisi"
            )
        )
    )

    val aytSubjects: List<SubjectCatalogItem> = listOf(
        SubjectCatalogItem(
            examType = ExamType.AYT,
            subject = SubjectKey.MATEMATIK,
            subtitle = "Türev, İntegral, Analitik",
            suggestedTopics = listOf(
                "Polinomlar",
                "İkinci Dereceden Denklemler",
                "Parabol",
                "Trigonometri",
                "Logaritma",
                "Diziler",
                "Limit ve Süreklilik",
                "Türev",
                "İntegral",
                "Analitik Geometri",
                "Çember Analitiği"
            )
        ),
        SubjectCatalogItem(
            examType = ExamType.AYT,
            subject = SubjectKey.FIZIK,
            subtitle = "Mekanik, Manyetizma, Modern",
            suggestedTopics = listOf(
                "Vektörler ve Kuvvet",
                "Bağıl ve Atış Hareketleri",
                "İtme ve Momentum",
                "Tork ve Denge",
                "Elektrik ve Manyetizma",
                "Çembersel Hareket",
                "Basit Harmonik Hareket",
                "Dalga Mekaniği",
                "Atom ve Modern Fizik"
            )
        ),
        SubjectCatalogItem(
            examType = ExamType.AYT,
            subject = SubjectKey.KIMYA,
            subtitle = "Denge, Elektrokimya, Organik",
            suggestedTopics = listOf(
                "Modern Atom Teorisi",
                "Gazlar",
                "Sıvı Çözeltiler",
                "Kimyasal Tepkimelerde Enerji",
                "Tepkimelerde Hız",
                "Kimyasal Denge",
                "Asit-Baz Dengesi ve Kçç",
                "Elektrokimya",
                "Organik Kimya"
            )
        ),
        SubjectCatalogItem(
            examType = ExamType.AYT,
            subject = SubjectKey.BIYOLOJI,
            subtitle = "Sistemler, DNA, Fotosentez",
            suggestedTopics = listOf(
                "Sinir ve Endokrin Sistem",
                "Duyu Organları",
                "Destek ve Hareket",
                "Sindirim ve Dolaşım",
                "Solunum ve Boşaltım",
                "Üreme Sistemi",
                "Nükleik Asitler ve Protein",
                "Fotosentez ve Solunum",
                "Bitki Biyolojisi"
            )
        )
    )

    fun subjectsFor(examType: ExamType): List<SubjectCatalogItem> = when (examType) {
        ExamType.TYT -> tytSubjects
        ExamType.AYT -> aytSubjects
    }

    fun find(examType: ExamType, subjectKey: SubjectKey): SubjectCatalogItem =
        subjectsFor(examType).firstOrNull { it.subject == subjectKey }
            ?: subjectsFor(examType).first()
}

enum class ErrorReason(val label: String) {
    BILGI("Bilgi Eksikliği"),
    ISLEM("İşlem Hatası"),
    SORU_KOKU("Soru Kökü"),
    ZAMAN("Zaman Yetmedi"),
    UNUTMA("Unutmuşum");

    companion object {
        fun fromLabelOrNull(value: String): ErrorReason? =
            entries.firstOrNull { it.label == value || it.name == value }
    }
}

enum class Difficulty(val label: String, val level: Int) {
    KOLAY("Kolay", 1),
    ORTA("Orta", 2),
    ZOR("Zor", 3);

    companion object {
        fun fromLabel(value: String): Difficulty =
            entries.firstOrNull { it.label == value || it.name == value } ?: ORTA
    }
}
