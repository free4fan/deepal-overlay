# AGENTS — deepal-overlay

Краткая рамка для агента. **Источники истины — `prompt.md` §3 (жёсткие
правила) и `TASKS.md` «Рабочие правила»**; этот файл — навигация, дублей
правил здесь нет. Контекст сессии: `TASKS.md` (задачи + история),
`CHANGELOG.md` (релизы), `DESIGN.md` (инвариант dp/sp id-first).

## Цикл релиза (всегда этот порядок)

1. **Контракт/аудит ДО правки** — золотой baseline и diff; в отчёте список
   изменённых узлов с объяснением каждого.
2. **Код** (или данные).
3. **Оффлайн-гейты** до сборки:
   - `python3 tools/_snapshot_225.py tools/golden/snap_preT38_225.json` →
     self-diff 171/171 (референс в репо, не в /tmp);
   - `python3 tools/density_sweep.py` → `VERDICT: PASS`, exit=0.
4. **Сборка**: `./gradlew assembleDebug && cp app/build/outputs/apk/debug/app-debug.apk deepal-overlay.apk`,
   bump `versionCode`/`versionName` в `app/build.gradle`, md5 в CHANGELOG.
5. **Live-верификация** на телефоне (Pixel 9 Pro, 960×2142 @ 360dpi, RU,
   word_wrap=off, dark_overlay=off) — без неё задача не закрывается
   (кроме «verified in APK» при оффлайне телефона).
6. **CHANGELOG + TASKS** (live-секция) → коммит → push → GitHub-релиз
   (по запросу пользователя).

## Твёрдые догмы

- **Один PR = одна причина.** Словарь и геометрия — **разные релизы**.
- **Мораторий на новые геометрические гейты** (px-эвристики заморожены;
  позиционирование — id-first из `view_profiles.json`, см. DESIGN.md).
- **GONE-строки не удалять** из словарей (суперсет-практика с v2.10.12).
- **Бренд: 深蓝 = Deepal** (никогда не «Dark blue»/«Темно-синий»);
  формат-спецификаторы (%d/%s/%%) сохраняются 1:1.
- **Отчёты — только инварианты покрытия CJK-бокса**, не px-хардгарды.
- **Регрессия ≠ изменение**: нецелевой сдвиг — либо баг, либо «осознанно
  расширено» в CHANGELOG.

## Ключевые файлы

- Словари: `app/src/main/assets/dict_zh_en.json`, `dict_zh_ru.json`
  (суперсет: новые строки дописываются, старые не трогаются).
- Профиль: `app/src/main/assets/view_profiles.json` (sp/sl/g/btn/p —
  единственное, что рантайм читает из него).
- **Свежий APK Deepal — без участия пользователя**:
  `python3 tools/fetch_deepal_apk.py [--download OUT]` — сам находит
  актуальную версию (страница app-download → env.js → API
  `app-api.deepal.com.cn/version/appapi/v1/grayRelease/findLastVersion`)
  и скачивает официальный APK с md5. Проверено 12-21: вернул ровно
  пользовательский URL v1.10.7/1919, md5 совпал.
- Пайплайн словарей: `tools/extract_strings.py` (aapt2-дамп APK) →
  `tools/translate_batch.py` (Google-сырьё; env `INPUT_FILE`,
  `DICT_ZH_EN`, `DICT_ZH_RU`) → **ручная чистка** (LLM-перевод не
  проходит в словари без чистки: форматтеры, бренд, глоссарий).
- Гейты: `tools/_snapshot_225.py` + `tools/golden/snap_preT38_225.json`,
  `tools/density_sweep.py`, `tools/decompile_ids.py` (версионный аудит).
- A11y-сервис: `app/src/main/java/com/walter/overlay/TranslationService.java`,
  позиционирование — `InlineOverlayManager.java` + `ProfileAlign.java`.

## Телефон (общий с пользователем)

- Перед скриншотами/тапами — **проверить foreground**
  (`dumpsys window | grep mCurrentFocus`).
- Wireless ADB меняет порт при переподключении — `adb devices` заново.
- После переустановки оверлея a11y-биндинг умирает — вернуть **полной
  строкой** `settings put secure enabled_accessibility_services
  com.walter.overlay/com.walter.overlay.TranslationService` +
  `settings put secure accessibility_enabled 1`, проверить
  `dumpsys accessibility | grep "Bound services"`.
- Не тапать «Конечно» в диалоге keyless-driving.

## Релизы GitHub (нет gh CLI)

- Токен: `~/.git-credentials` (строка `https://<user>:<token>@github.com`,
  auth `token <p>`).
- Asset-эндпоинт `api.github.com/.../assets` здесь 404 — использовать
  `upload_url` релиза (`uploads.github.com`) с `?name=` **ровно один раз**
  и raw-binary телом (`Content-Type: application/octet-stream`).
- Имя ассета: `deepal-overlay-v{version}.apk`; tag — лёгкий; после
  загрузки — верификация re-download по md5.
