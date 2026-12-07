# Zəng Yazıcı (Realme RMX3491 / Android 13)

Gələn zəngə cavab verəndə avtomatik yazmağa başlayır, zəng bitəndə faylı
`Music/ZengYazilari` qovluğuna `.m4a` kimi saxlayır.

## GitHub-a yükləmə (0-dan)
1. ZIP-i açın. github.com-da yeni **boş** repo yaradın.
2. Açılmış qovluğun **içindəkiləri** (app, build.gradle.kts, settings.gradle.kts, gradle.properties, README.md) sürükləyib yükləyin → **Commit changes**.
3. **Add file → Create new file**. Ad: `.github/workflows/build.yml`.
   Məzmun: `WORKFLOW-build.yml.txt` faylının içindəkini yapışdırın → **Commit changes**.
4. **Actions** bölməsində yığım başlayacaq (3-6 dəq). Bitəndə **Artifacts → ZengYazici-debug-apk** yükləyin.

## İstifadə
1. Proqramı açın → **İcazələri ver**.
2. **Batareya məhdudiyyətini ləğv et**.
3. **Yazmağı BAŞLAT**.
4. Zəngə cavab verin: dinamik avtomatik açılır, yazı başlayır.

Realme: Ayarlar → Tətbiqlər → Zəng Yazıcı → Avtomatik başlatma + Batareya: Məhdudiyyətsiz.

## Məhdudiyyət
Android 13 sıradan proqramlara zəng kanalından yazmağı qadağan edir; yazı mikrofondan gedir.
Qarşı tərəfin səsi dinamikdən mikrofona düşür.

## Hüquqi qeyd
Başqasının danışığını razılığı olmadan yazmaq/yaymaq qanunla problem yarada bilər.
