# QeydKitabcasi

Android tətbiqi (Kotlin + Jetpack Compose).

## Xüsusiyyətlər
- Xəbərdarlıqlar (vaxt, səs/musiqi)
- Maliyyə izləmə (gündəlik/həftəlik/aylıq/illik)
- Kateqoriya, axtarış, filtr, qəbz şəkli
- Büdcə və aşım xəbərdarlığı
- PIN kilidi, qaranlıq rejim
- Ehtiyat nüsxəsi (ixrac/idxal)
- GitHub Releases-dən tətbiq içi yeniləmə yoxlaması

## Qurma
1. JDK 17 və Android SDK quraşdırın.
2. `./gradlew assembleDebug`

## Yeniləmə
`MainActivity.kt`-də `GITHUB_REPO` sabitini öz GitHub repo adınızla əvəz edin (məs: `istifadeci/QeydKitabcasi`).
Yeni versiya üçün tag yaradın: `git tag v1.1 && git push origin v1.1`. GitHub Actions APK-nı build edib Release-ə əlavə edəcək.
