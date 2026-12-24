package io.github.khaledx5.kalteh.domain

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The words of signing in and of the copy on Drive. */
class AccountTexts(private val texts: Texts) {
    private val moment = DateTimeFormatter.ofPattern("d/M/yyyy h:mm a", texts.locale)

    private fun t(arabic: String, english: String) = texts.t(arabic, english)

    private fun moment(text: String) = LocalDateTime.parse(text).format(moment)

    val welcome = t("أهلاً بيك", "Welcome")
    val google = t("ادخل بحساب Google", "Sign in with Google")
    val googleHint = t(
        "بياناتك تتحفظ على Drive بتاعك إنت، وترجعلك لو غيّرت الموبايل.",
        "Your data is saved on your own Drive, and comes back if you change your phone.",
    )
    val guest = t("كمّل كضيف", "Continue as a guest")
    val guestHint = t(
        "من غير حساب. بياناتك تفضل على الموبايل ده بس.",
        "No account. Your data stays on this phone only.",
    )
    val later = t("تقدر تدخل بحسابك بعدين من الإعدادات.", "You can sign in later from the settings.")
    val title = t("الحساب", "Account")
    val working = t("ثواني...", "One moment...")
    val notSaved = t("لسه ما اتحفظش على Drive.", "Not saved on Drive yet.")
    val onlyThisApp = t(
        "التطبيق بيشوف الملف بتاعه بس، ومش بيشوف باقي ملفاتك. الصور مش بتتحفظ.",
        "The app sees only its own file and none of your others. Photos are not saved.",
    )
    val saveNow = t("احفظ دلوقتي", "Save now")
    val allSaved = t("كل بياناتك محفوظة على Drive", "All your data is saved on Drive")
    val signOut = t("اخرج من الحساب", "Sign out")
    val signOutHint = t(
        "بياناتك هتفضل على الموبايل، والنسخة هتفضل على Drive، بس مش هتتحدّث.",
        "Your data stays on the phone and the copy stays on Drive, but it is no longer updated.",
    )
    val deleteCopy = t("امسح النسخة من Drive", "Delete the copy on Drive")
    val deleteHint = t(
        "النسخة هتتمسح نهائي وهتخرج من الحساب. بياناتك هتفضل على الموبايل ده.",
        "The copy is deleted for good and you are signed out. Your data stays on this phone.",
    )
    val copyDeleted = t("النسخة اتمسحت من Drive", "The copy on Drive is deleted")
    val notAllowed = t("ما دخلتش بالحساب. تقدر تجرّب تاني.", "You are not signed in. You can try again.")
    val twoCopies = t("أنهي نسخة تكمّل بيها؟", "Which copy do you want to keep?")
    val otherIsLost = t("النسخة التانية هتتمسح.", "The other one will be deleted.")
    val keepPhone = t("اللي على الموبايل", "The one on this phone")
    val keepDrive = t("اللي على Drive", "The one on Drive")
    val saveWaits = t("الحفظ واقف لحد ما تختار نسخة.", "Saving waits until you pick a copy.")
    val pick = t("اختار", "Choose")

    fun problem(problem: SyncProblem) = when (problem) {
        SyncProblem.OFFLINE -> t(
            "ما وصلناش لـ Google. اتأكد من النت وجرّب تاني.",
            "Google could not be reached. Check the internet and try again.",
        )

        SyncProblem.NO_ACCESS -> t("محتاج تدخل بحسابك تاني.", "You need to sign in again.")

        SyncProblem.UNREADABLE -> t(
            "النسخة اللي على Drive مش بتتقري. حدّث التطبيق وجرّب تاني.",
            "The copy on Drive cannot be read. Update the app and try again.",
        )

        SyncProblem.COPY_GONE -> t(
            "النسخة اتمسحت من Drive، فخرجنا من الحساب. بياناتك لسه على الموبايل.",
            "The copy on Drive was deleted, so you are signed out. Your data is still on this phone.",
        )
    }

    fun saved(at: String) = t("آخر حفظ على Drive: ${moment(at)}", "Last saved on Drive: ${moment(at)}")

    fun copy(title: String, backup: Backup): String {
        val role = backup.diary.settings.role?.let { "\n${texts.doctor.role(it)}" }.orEmpty()
        val time = backup.savedAt.takeIf(String::isNotEmpty)?.let { "\n${moment(it)}" }.orEmpty()
        val days = backup.diary.days.size
        val clients = backup.practice.clients.size
        val logged = t("أيام متسجلة: $days", "Logged days: $days")
        val people = if (clients > 0) t("\nمهتمين: $clients", "\nClients: $clients") else ""
        return "$title:$role$time\n$logged$people"
    }
}
