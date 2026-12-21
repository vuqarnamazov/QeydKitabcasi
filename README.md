# QeydKitabcasi

Xəbərdarlıqlar və şəxsi maliyyə üçün Android tətbiqi (Kotlin, Jetpack Compose, Material 3, Room). Android 7.0 və yuxarı.

## Nə edir

- **Xülasə:** balans, bu ayın gəliri və xərci, büdcə, yaxın xəbərdarlıqlar, son əməliyyatlar
- **Xəbərdarlıqlar:** bir dəfə, gündəlik, həftəlik; istənilən audio fayl; "Dayandır" və "10 dəqiqə sonra"; telefon yenidən yüklənəndə bərpa olunur
- **Ödənişlər:** gəlir/xərc, kateqoriya, qeyd, qəbz şəkli, təkrarlanan əməliyyatlar; gün/həftə/ay/il filtri, axtarış, kateqoriya diaqramı
- **Səsli yazma:** "50 çıxdı market" deyirsiniz: 50 ₼ xərc, başlıq "Market". "gəldi" gəlir deməkdir
- **Qeydlər:** gündəlik qeydlər, səslə və ya yazaraq
- **Görünüş "Təmiz Neon":** büdcə halqası, donut diaqram, 2 sütunlu qeydlər
- **Qəbz skanı:** yekun məbləği telefonun özündə oxuyur və xərclərə yazır; əmin deyilsə, yoxlamaq üçün forma açır
- **Aylıq büdcə:** 80% və 100%-də bildiriş
- **PIN və barmaq izi/üz**, açıq/qaranlıq rejim, Azərbaycan/İngilis/Rus dilləri
- **Ehtiyat nüsxəsi (JSON):** qəbz şəkilləri daxildir, səs faylları daxil deyil. Fayl şifrələnmir, etibarlı yerdə saxlayın.
- **Yeniləmə:** GitHub Releases-dən tapır, yükləyir və quraşdırıcını açır

## 1.x-dən keçid

Tətbiq köhnənin üstünə quraşdırılanda məlumat, PIN və büdcə özü köçürülür. Bunun üçün APK **eyni açarla** imzalanmalıdır.
Açar fərqlidirsə: köhnə tətbiqdə "Ehtiyat nüsxəsi (ixrac)" → köhnəni silin → yenisini quraşdırın → Ayarlar → İdxal et.

## Kodun quruluşu

| Qovluq | Məzmun |
|---|---|
| `domain/` | Hesablamalar: təkrar, dövr, məbləğ, versiya |
| `data/` | Room bazası, ayarlar, fayllar, ehtiyat nüsxəsi, köhnə məlumatın köçürülməsi |
| `alarm/` | Zəngin qurulması, səsin çalınması, bildirişlər |
| `security/` | PIN hash-i |
| `update/` | Yeniləmə (`GITHUB_REPO` sabiti `UpdateChecker.kt` faylındadır) |
| `ui/` | Mövzu, ümumi hissələr, ekranlar |

## Qurma

JDK 17 və Android SDK 34 lazımdır.

```
./gradlew testDebugUnitTest assembleDebug
```

## GitHub Actions və Release

Hər push-da testlər işləyir və APK "Artifacts" bölməsinə düşür. Release üçün repo → Settings → Secrets and variables → Actions bölməsinə bunları əlavə edin:

| Secret | Dəyər |
|---|---|
| `KEYSTORE_BASE64` | açar faylının base64 mətni |
| `KEYSTORE_PASSWORD` | açar faylının parolu |
| `KEY_ALIAS` | açarın adı |
| `KEY_PASSWORD` | açarın parolu |

Windows PowerShell-də base64 mətnini buferə kopyalamaq:

```
[Convert]::ToBase64String([IO.File]::ReadAllBytes("yol\acar.jks")) | Set-Clipboard
```

Yeni versiya: `app/build.gradle.kts`-də `versionCode` və `versionName`-i artırın, sonra:

```
git tag v2.0
git push origin v2.0
```
