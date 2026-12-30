# Список задач — deepal-overlay

Формат: новые пункты добавляю по мере работ и рекомендаций пользователя.
Устройство для проверки: Wireless ADB (порт меняется при переподключении,
127.0.0.1:* через USB-туннель; density 360, target_lang=RU, word_wrap=off,
dark_overlay=off).

## Активные
- **Т-60. Позиционирование из ревью (12-30, отложено из T-59; билд
  131/2.10.79) — ЗАКРЫТО (12-30, «давай завершай», live-регрессия).**
  (1) Фикс Minor-6: async showTranslation звала computeLayout с
  siblings=null → первая пилюля dict-miss-узла без neighbor-клампов/
  gapBelow/row-центрирования → visible jump до reconcile (≤3s).
  Фикс: `lastSpecs` (volatile, пишется в reconcile) передаётся как
  siblings с фильтрацией старого spec этого же узла по key
  (identity-skip не работает; старый spec в списке сделал бы
  row_sibling безусловным — в CHANGELOG формулировка починена).
  (2) PROFILE_BTN: решение
  ЗАдокументировано — остаётся reserved (comment честный с T-58;
  btn-id = 2, оба ловятся (F); в golden-171 их нет → wiring без
  атрибуции; OR-триггер = риск на незнакомых экранах; sl+btn-
  конфликт = 0 id). Возврат к wiring при появлении btn-id вне
  диалогов или требовании step-4-аудита. Гейты: self-diff 171/171,
  sweep PASS, unit 6/6. Live: дом/вкладки целы, адрес полный,
  стек без overlap, FATAL нет.
- **Т-61. Фикс регрессии T-59 (живой репорт 12-30): адресная плашка
  tvDes крупным шрифтом с «…» вместо полного мелкого текста —
  ЗАКРЫТО (12-30, live-гейт PASS, билд 130/2.10.78).**
  Bisect на устройстве (сборка с откатом только fix-2 из T-59)
  доказал виновника: wrapW=min(fitW,spec.width) — для длинного
  текста симуляция по узкой ширине проваливалась полностью →
  preview-стадия вместо полного wrap. Модель ревьюера-2 (клип
  последней строки) верна для коротких текстов в полосе
  (spec.width−2padH, fitW−2padH), но narrow-width-only регрессила
  длинные. Фикс двухпроходный: pass 0 DRAWN-width (анти-клип),
  pass 1 fitW fallback (pre-T-59), preview только если провалились
  оба; mirror-sync синхронно. Атрибуция: self-diff 171/171 (0
  движений; tvDes не в golden-171 — восстановление подтверждено
  live), sweep PASS, unit 6/6. Live: адрес полный мелкий в 4
  строках, плитки целы, стек без overlap. Урок: геометрия-правки
  из ревью обязаны переживать live-bisect; модель не панацея.
- **Т-60. Позиционирование из ревью (12-30, отложено из T-59):
  siblings в async showTranslation + wiring PROFILE_BTN в гейт (F).**
  (1) Minor-6 ревьюера-2: TranslationService ~1246 звонит
  inlineManager.showTranslation с siblings=null → первая пилюля
  dict-miss-узла без neighbor-клампов/gapBelow/row-центрирования →
  visible jump до следующего reconcile (≤3s watchdog). Фикс: stash
  последнего specs-list в InlineOverlayManager и передавать как
  siblings из showTranslation (или отложить позиционирование до
  reconcile).
  (2) PROFILE_BTN computed но не consumed (alignFor consulted только
  для PROFILE_CENTER в ~1349): wiring в решение гейта (F) = goal
  step-4 («один decision point»); сегодня behaviorally ok ((F) ловит
  tvNegative/tvPositive геометрически), но comment/enum обещают
  id-семантику. Либо wiring + golden-атрибуция, либо честный comment
  (в T-58 уже помечен reserved). Обе правки меняют позиционирование
  вне golden-пути → mirror-sync + re-baseline при движении ddy.
- **Т-59. Геометрия-фиксы из код-ревью (12-30, из T-58 ревьюера-2;
  билд 129/2.10.77) — ЗАКРЫТО (12-30, live-гейт PASS).**
  (1) overlap-guard строки мерял низ NODE вместо низа ПИЛЮЛИ (мёртвый
  `upY` — интент) → стек тёмных боксов до ~2 строк; фикс
  `upBottom = max(sBottom, upY+up.height)`. (2) tallIconBox:
  sim wrapW=fitW при draw min(fitW,spec.width) → клип последней
  строки в полосе (spec.width−2padH, fitW−2padH); фикс
  `wrapW = tallIconBox ? min : fitW` (на sim-стадии preview всегда
  null — preview-стадия только при провале симуляции). Mirror-sync
  в density_sweep_mir.py синхронно. Атрибуция: self-diff 171/171 —
  0 ddy/height-движений на golden-171 (фиксы на не-golden путях:
  стеки колонок, полоса плиток); sweep PASS; unit 6/6. Live: стек
  «Цифровой ключ/Bluetooth» без overlap, плитки без клипа; T-52-
  сброс подтверждён; FATAL нет. Отложено в T-60: siblings async +
  PROFILE_BTN wiring. РЕГРЕССИЯ fix-2: длинный текст (tvDes) →
  preview вместо полного wrap — починено двухпроходным wrap в T-61
  (CHANGELOG v2.10.78); fix-1 (overlap-guard) регрессий не дал.
- **Т-58. Код-ревью проекта (12-30, запрос «сделай ревью нашего
  проекта, найди баги или улучши существующий код»; билд 128/2.10.76)
  — ЗАКРЫТО (12-30, live-спот-чек).** Три ревьюера-сабагента
  параллельно (TranslationService 1519 строк; InlineOverlayManager+
  ProfileAlign 1767; MainActivity+manifest+tools); все замечания
  верифицированы personally до фикса. Фиксы не-геометрии: EN-гэп
  `一键添加` (паритет 5736/5736 + parity-отчёты в extract/translate);
  atomic save + exit-code в translate_batch; raw-key write-back +
  без trailing newline в improve_translations; .apk-валидация +
  None-гарды в fetch_deepal_apk; manifest (<queries>, −FOREGROUND_
  SERVICE, allowBackup=false); proguard keepattributes;
  TranslationService (tagged-ключи через secondary-индекс, JMM-
  порядок dictLoaded, negative-cache+backoff+inFlight, toggleButton
  в catch, notif dedup/volatile, isTargetPackage ужесточён);
  InlineOverlayManager (bg-ключ с radius, START→LEFT, comment
  PROFILE_BTN). Отложено в T-59: 2 Important + Minor-6 + PROFILE_BTN
  wiring (геометрия). Gates: self-diff 171/171, sweep PASS, unit
  6/6. Live: T-52-сброс подтверждён, «Мой» переведён, FATAL нет.
- **Т-57. Deepal v1.10.8 (code 1920) — словари +34 (реферальная
  система), APK скачан self-service (12-30, запрос «появилась новая
  версия программы, надо обновить нашу»; билд 127/2.10.75)
  — ЗАКРЫТО (12-30, live-гейт PASS).**
  Первый боевой прогон `tools/fetch_deepal_apk.py` (self-service с
  12-21): API `grayRelease/findLastVersion` → v1.10.8/1920, url
  files.deepal.com.cn/…/5C6CD102….apk, md5 `e0ea6f2e…`. Словари
  data-only: EN 5701→5735, RU 5702→5736 (+34); чистка 33 записи
  (аудиты 0/0/0; суперсет 0 lost/0 changed). GONE 456 не удалены.
  Версионный аудит v1.10.7→1.10.8: layout id 9221→9260 (+39/−0),
  layout 2529→2540 (+11 `recommendedpurchase_*`); профиль 0
  изменений — 9 sp-loss (definite→None; профиль хранит sp) +
  ll_poster_invite sl/grav-сдвиг (профиль фиксирует sl:1/fw). Gates:
  self-diff 171/171, sweep PASS exit=0. **Live PASS (12-30):**
  телефон переподключён (порт 40995), Deepal уже 1.10.8
  (автообновление), оверлей 126→127, a11y-ребинд → Bound жив;
  ON после ребута сброшен в OFF (T-52) → включён через UI;
  регрессия: главный + «Мой» переведены полностью; реферальный
  хом (InviteFriendV1Activity) с пилюлями, бренд «Партнёр Deepal»;
  правила/QA = H5 (вне словаря). Триаж curation-кандидата
  следующего релиза: сырые записи раннего Google на новых экранах
  (海报邀请→«плакат приглашение», 了解规则→«Знай правила»,
  猜你想问/常见QA коллизия «Частые вопросы») + runtime-Google табов
  со счётчиком (锁单记录 (0)) — не тронуты (суперсет 0 changed).
  Инцидент: слепой тап y=1960 → WeChat-мини-программа (навигация
  реально на y=2052; телефон общий — тапы только по дампу).
- **Т-56. Deepal v1.10.7 (code 1919) — словари +601, версионный аудит
  (12-21, запрос «скачай новую версию и обнови словари»; билд 126/2.10.74)
  — ЗАКРЫТО (12-21, live-гейт PASS).**
  APK: официальный (ссылку дал пользователь, files.deepal.com.cn), md5
  `2848589c8d4386efba53bea8530b8b5a` = листинг магазина (1919). Словари
  data-only: EN 5100→5701, RU 5101→5702 (+601); пайплайн T-50
  (extract→translate_batch 601/601, 0 ошибок→ручная чистка 432 записи).
  Аудит чистки: форматтеры 0 (было 4), бренд 深蓝 0 (было 8), CJK 0;
  существующие записи не тронуты (0 lost/0 changed; 7 затёртых
  FIX-таблицей откатаны). Конвенции первых встреч: автобренды
  (BAIC/BYD/GAC/Voyah/Avatr/AITO/Luxeed/Stelato/Maextro/Seres/
  FangChengBao/Chery/JAC/Dongfeng Mengshi), 元/度=юань/кВт·ч, 即插即充=
  Plug and Charge, 领航辅助=Pilot Assist, 行程轨迹=трек поездки. GONE 455
  не удаляем (суперсет). Версионный аудит v1.10.4→1.10.7: layout id
  8200→9221 (+1095/−74), layout-файлы 2400→2544 (+163/−19: ADS/платежи
  ads_*/adsc_*/activity_payment_detail; −19 = старый RDA/RPA). Профиль:
  0 изменений — 2 sp-сдвига (page_title 16.3→18.0, file_name_tv
  16.5→14.0): профиль хранит старые sp, оверлей app-сп не читает;
  16 sp-gains (12.0–18.5) при profile sp=None → остаётся эстимейт;
  12 sl-инверсий (True→False) — профиль фиксирует sl:1, startLockedIds
  строится только из профиля. Gates: self-diff 171/171, sweep PASS
  exit=0 (0 unknown/4 known-bounded/39 mirror floor). **Live PASS
  (12-21):** телефон оффлайн до 11:07 (порт → 38421), Deepal был снят
  → поставлен v1.10.7/1919 + билд 126, a11y-ребинд (полная строка
  settings put) → Bound services жив. Новые +601-строки подтверждены
  на живом (нативные): Зарядка, Обзор поездки/Ранги, Мои медали,
  новый экран «Запись на обслуживание» целиком, отчёт поездки
  (Совокупное сокращение выбросов/среднее энергопотребление/
  Предполагаемая экономия/общий пробег), карта зарядки (Рядом/
  Поиск/Общественная зарядка/Ближайшие/Фильтр), Обзор (Сообщество/
  Мероприятие/Запись на тест-драйв/Предзаказ всей линейки).
  **Бренд на живом:** 深蓝相伴→«Deepal был с тобой». CJK-остатки =
  известные классы (0 оверлей-регрессий): (1) runtime-составка
  «число+единица» одной нодой (179 天/5.6 元/− − 天) — whole-node
  lookup не бьёт по словарю (known-limit, класс T-50-баннера);
  (2) H5/WebView-отчёт h5.EventsActivity (能耗趋势/11月报告已送达) —
  вне нативной string-таблицы; (3) CJK в image-ассетах купонов +
  сервер-карусель; (4) контент пользователей; (5) сторонняя карта
  高德地图. **Триаж (не релизный):** одиночный 天 в словаре = «небо»
  (существующая с v1.10.4) — контекстная ловушка (в «179 天» = дней),
  но nodal «179 天» словарь не бьёт → действие на будущее
  (многознаковые составные ключи).
- **Т-55. Код-ревью T-52/53/54 (ub-mode, 11-20) — ЗАКРЫТО (11-20,
  device-верификация).** (1) Баг T-54: `R.string.error_prefix +
  e.getMessage()` в fallback-toast = int-ресурс-ид + строка →
  «2131558402: ...» — исправлено getString() (паттерн 116). (2) T-53:
  окно кнопки без layoutInDisplayCutoutMode=ALWAYS (T-51 класс) — drag
  в cutout-полосу (y<153) + рестарт → отрисовка со смещением; флаг
  добавлен. (3) Регрессия из п.5, пойманная live: поле prefs в
  MainActivity инициализировалось после applyTheme()/applyLocale()
  (36-37 vs 67) → NPE на старте (FATAL); фикс — инициализация в первой
  строке onCreate, дубль удалён. (4) Рефакторинг: чистая
  `computeInitialState(...)` (статик, пакет-private) — решение T-52
  «старт ON/OFF» из onServiceConnected (CRAP~22); perist/log от дельты.
  (5) Первые unit-тесты проекта: TranslationServiceTest 6/6 (truth table
  16/16 + именованные случаи; junit:4.13.2 оффлайн). (6) Единое поле
  prefs (17→2 getSharedPreferences). Gates: testDebugUnitTest 6/6 PASS;
  build 125/2.10.73 чисто (md5 `6a274d35b96cc02ac2cf15e62b890d9e`).
  **Live (125):** краш п.3 пойман на живом (12:57 FATAL при старте) →
  фикс → чистый старт, reactivate ON, кнопка пиксель-в-пиксель
  [847,239] (=prefs); drag в cutout-полосу → frame [847,58] (top 58<153,
  до фикса кламп) + toggle_y=58; нечистый килл + T-50-ребинд (флаги
  null/0 → полная строка settings put, как в прошлый раз) →
  `translation reset to OFF` (T-52) + открытие приложения → кнопка
  пиксель-в-пиксель [847,58] в cutout-полосе, без смещения.
- **Т-54. Секция «О программе» со ссылкой на GitHub (11-05, запрос
  пользователя; билд 124/2.10.72) — ЗАКРЫТО (11-05, device-верификация).**
  Новая карточка в самом низу MainActivity (под кнопками выхода — по
  правке пользователя после первого варианта «над кнопками»), в стиле
  остальных: описание (перевод интерфейса Deepal в реальном времени,
  a11y-сервис, перевод плашками, перетаскиваемая кнопка ON/OFF) + версия
  из BuildConfig + кнопка «View on GitHub» → ACTION_VIEW на
  https://github.com/free4fan/deepal-overlay (без браузера — toast,
  house-style). Строки EN/RU. Gates: build 124 компилируется чисто (md5
  `ea5e3505125b729837581777ed8dfa56`); только layout/strings/MainActivity
  (self-diff/sweep N/A). **Live (124):** карточка в самом низу под
  кнопками выхода (скриншот), описание/версия v2.10.72 на месте; тап по
  «Открыть GitHub» (bounds из uiautomator, центр (480,1917)) → Chrome
  открывает github.com/free4fan/deepal-overlay (страница репо
  загрузилась, скриншот).
- **Т-53. Кнопку ON/OFF нельзя перетащить — неудобно при передаче
  телефона (11-04, запрос пользователя; билд 123/2.10.70→123/2.10.71)
  — ЗАКРЫТО (11-04, device-верификация).** Форма: окно TOP|END→абсолютные
  TOP|LEFT (экран из realDisplaySize, не «оконные» метрики сервиса);
  drag+тап в одном OnTouchListener (slop 10dp; MOVE переписывает
  params.x/y от ANCHOR в DOWN — updateViewLayout асинхронный, по-
  событийные дельты дрейфуют); позиция toggle_x/toggle_y персистится
  при отпускании — после T-52-рестарта кнопка не прыгает в угол; при
  создании кламп в текущий экран (поворот/старая сборка); первый запуск
  = бывшее место (правый верх 20/120dp); без снапинга/позиций на
  человека (решение). Gates: build 123 компилируется чисто (md5
  `eebed149d052e4d32e91a720e90033ae`); layout-код не тронут (self-diff/
  sweep N/A). **Live (123):** дефолт [825,423]; drag via input swipe:
  одиночные оси ±1px, 2с-диагональ ±1px; клик после драга ON→OFF→ON,
  позиция не сместилась; запоминание: нечистый килл + системный ребинд
  (T-52-сброс, лог `translation reset to OFF` пойман) + открытие
  приложения → кнопка пиксель-в-пиксель на утащенной позиции (frame
  [51,1849][141,1939] = ожидание). Сайд-находки: a11y-флаги застали в
  null/0 (сервис выключен в настройках) — восстановлено полной строкой
  settings put (протокол T-50); длинный swipe вдоль левого края —
  back-gesture-интерференция инъекции (не код: контрольные тесты чисты).
- **Т-52. ON «возрождается» после авто-рестарта системы: зелёная кнопка
  появляется «сама» (11-04, live-наблюдение пользователя + live-репро;
  билд 122/2.10.70) — ЗАКРЫТО (11-04, live-верификация пройдена).** Репро (телефон): кнопка ON → ребут → кнопка ON без
  действий. Корень: перевод — AccessibilityService — система сама
  переподключает его после ребута/килла процесса; других путей
  самозапуска в коде нет (манифест + grep-аудит BOOT_COMPLETED/
  AlarmManager/WorkManager/JobScheduler/startService чисты).
  `onServiceConnected` читал персистентный `translation_enabled=true`
  и рисовал кнопку: v2.10.2 закрыл только OFF-половину контракта.
  Фикс: (1) `session_alive`-маркер (ставится в onServiceConnected,
  чистится в onDestroy: чистая остановка его удаляет, нечистая смерть
  — оставляет true); (2) сброс ON→OFF на первом коннекте НОВОГО
  процесса (`firstConnectThisProcess`-статик, сам килл сбрасывает;
  rebind в том же процессе тоггл не трогает); (3) гонка «открыл
  приложение — а оно OFF»: `reactivate(ctx)` (сигнатура изменена,
  caller один — MainActivity.onResume) при instance==null пишет
  одноразовый `app_opened_service_down` — открытие приложения = явное
  включение (spec v2.10.2), такое подключение ON не сбрасывает.
  Чистая остановка (выкл. в настройках a11y) → повторное включение в
  настройках: персистентный ON восстанавливается (явное действие).
  Gates: build 122 компилируется чисто (md5
  `96faf6d40137b837000a98d6cc438c6a`); layout-код не тронут (self-diff/
  sweep N/A). **Live (122, пройдено 11-04):** ON → ребут → кнопки нет
  (наблюдение пользователя). Доказательство механизма: процесс сервиса
  стартовал на 24с аптайма (age == uptime — система сама подняла процесс
  и переподключила a11y-биндинг на boot; не зомби-биндинг по T-50).
  Prefs после ребута: session_alive=true; translation_enabled=true —
  восстановлен явным открытием приложения (reactivate, spec v2.10.2).
  Строка reset-to-OFF из boot-лога не сохранилась (буфер logcat
  переписался за 30 мин на активном телефоне) — поведенческое +
  временнóе доказательство достаточное.
- **Т-51. Пилюля выше cutout-полосы клампится WM вниз: заголовок shop
  «Магазин» на 41px ниже CJK (11-02, live-наблюдение в ходе T-50-прогона;
  билд 121/2.10.69) — ЗАКРЫТО (11-02).** Корень (доказано dumpsys): app
  рисует edge-to-edge, узел 商城 title y=128 (пills.json просит окно
  (51,112)), а display-cutout (дырка камеры, boundingRect y0–153) задаёт
  safe-inset top=153 → WM ставит окно в (51,153): `attrs=(51,112)` vs
  `frame=[51,153][310,274]`. Сляб отрисовывается 152–274 вместо
  112–233: верх CJK (146–200) выглядывает над пилюлей, низ сляба
  нависает на 74px под текстом. Прочие пилюли экрана не клампятся
  (проверено построчно: reported==rendered у всех остальных). Pre-existing
  (baseline v2.10.44 клампится так же, 152–274). Класс дефекта: в прогоне
  t50_v1104 над cutout-зоной (y<153) просились 11 пилюль — explore-
  субтабы (144/147), «Свернуть» (89), «Быстрый холод/нагрев» (−8).
  Фикс (1 стр.): `layoutInDisplayCutoutMode=MODE_ALWAYS` (API≥28) у
  pill-окон в `InlineOverlayManager.create()` (trusted overlay;
  NOT_TOUCHABLE+transparent — рисование под дыркой безвредно);
  computeLayout не тронут. **Gates:** self-diff 171/171 по
  `snap_preT38_225.json` (актуальный референс; `snap_iter2_225.json` —
  пред-T-37 артефакт, 127/171, не референс — поймано до коммита), sweep
  PASS exit=0 (0 unknown, 4 known-bounded + 39 mirror-boundary). **Live
  (121):** shop title сляб 112–232 (было 152–273), CJK 商城 покрыт,
  frame==запрошенное; explore-субтабы 144–229/147–226 = запрошенное
  (было кламп 153+); регрессия: таб-пилюли 2020–2083, shop-msg 1028+ —
  не сдвинулись. Сайд-эффект переустановки: a11y-биндинг умер (Bound
  services:{}) — восстановлен полной строкой settings put +
  accessibility_enabled 1 (протокол T-50). md5
  `c10a4746a8e193bd1c501b230b572b66`.
- **Т-50. Deepal v1.10.4 (code 1916) — новая версия приложения (10-30;
  билд 120/2.10.68; ЗАКРЫТО 11-02 — live-гейт пройден, PASS).**
  Словарь +4 (EN 5096→5100, RU 5097→5101): 其他号码登录, хвост
  описания (…和本地活动…蓝牙钥匙…), 自动登录失败…, шаблон согласия
  %1$s/%2$s/%3$s (深蓝=Deepal, форматтеры 1:1) — Google-сырьё
  вычищено вручную (LLM-API 10.0.0.128:11434 недоступен). GONE 448
  не удаляются (153 — в новые локали самого приложения: v1.10.4
  впервые шлёт свою мультиязычную таблицу ru 493/en 586/ja 151…;
  295 — Huawei-ADS/серверные строки не в string-таблице).
  Версионный аудит (декомпы /tmp/deepal_res_dec → /tmp/deepal_res_v1104,
  декомпы live в /tmp — артефакты: /tmp/opencode/verdiff/):
  8169→8200 id (+38/−7), 11 новых/10 удалённых layout (coupons-
  экосистема ушла), 486 реально изменились (FloatingAdTipsView в
  activity_main gone, parking-photos). **view_profiles.json: 0
  изменений** — (1) 3 id приобрели sp (tvCouponNeedNum 11/tvCouponDes
  12/banner_title 20), в профиле sp=None → рантайм 0 изменений (дано
  для T-38b-кюрации); (2) tv_charging_title/tv_car_purchase_title
  20 vs 18 = намеренный T-48 override, НЕ регрессия; (3) 17
  startLock-flips = только новые/изменённые layout (viewTop/tvCount —
  parking-photos), golden-скрины от профиля не зависят; (4) 7
  профиль-идов исчезли (coupons) — мёртвые, lookup-безопасны.
  Gates: self-diff 171/171 + sweep PASS exit=0 (0 unknown).
  **Live (11-02, билд 120, PASS):** прогон 11 экранов
  `tools/golden/t50_v1104/` (runid `t50_v1104_20261102`); diff vs
  baseline билд 96 = **199 HARD-сигналов, 0 регрессий оверлея**:
  NODE-CHG 90 (layout v1.10.4: mashina_top +46, mashina_scroll −265,
  service_acc +392, trip_info −54, my_tab, explore), NEW/GONE 39/30
  (контент/фид/таймстемпы + смена состояний: explore-фид, parking-
  меню, coupons-энтри GONE, my_tab-таймстемпы 6ч→3ч/7д→2д + «1
  непрочитанный», 蓝星值 3984→3973; trip_info = полный отчёт в
  baseline vs свёрнутая карточка в new — историческая конвенция),
  MOVED-rel 40 (следование за app-нодами + намеренная эволюция
  билдов 96→120: T-48 sp-override ровно 2 service-заголовка, T-37
  fit-to-text ширина). Адвисории «CJK not covered» (mx-узлы)
  срабатывают и в baseline — визуально подтверждено, что CJK покрыт
  (вырезки 商城/设置车辆/我的爱车/保养提醒/权益/行程概览 без CJK вне
  пилюль). **Аномалия mid-run (отчёт пользователя): shop-заголовок
  «Магазин» — CJK 商城 над слябом, сляб +41px → T-51 (WM cutout-кламп),
  закрыт в 121/2.10.69 (см. Т-51 выше).**
  **Триаж (не блокирует закрытие):** (1) my_tab-username:
  霸道吉他手82qw → «Властный гитарист 82qw» — пользовательские данные
  (нод без resource-id), runtime-Google-фолбэк; машинное качество
  перевода ника — показать пользователю (есть и в baseline — не
  дифф-сигнал); (2) explore-баннер = ротационная server-карусель:
  слайд-строки (深蓝汽车10月全球销量32602辆！, 了解新车, 查看全部车系,
  S05-300k) не в string-таблице APK и не в словаре — фолбэк-класс по
  дизайну (GONE-448 практика); захват поймал смену слайдов (pills.json
  = пилюля пред. слайда, скриншот = новый слайд CJK); (3) my_tab-
  захват: 0 из 33 пилюль отрисовано на скриншоте — идентично
  baseline (a11y-сервис ещё обрабатывал экран; pills.json-геометрия
  валидна) — артефакт тайминга захвата; (4) 4 новые словарь-строки
  логина верифицированы в APK (live-недостижимы без logout); (5)
  «двойная пилюля Двойной Девятки» explore = baseline-пост (title+body
  = 2 сляба карточки поста), в new-прогоне поста нет — дублей нет.
- **Т-35. DP-рефакторинг `computeLayout` по списку sweep — ЗАВЕРШЁН (10-22,
  milestone закрыт; plan-артефакт — DESIGN.md «ПЛАН DP-РЕФАКТОРИНГА
  (10-22)»).** Формулировка финального состояния: dp-рефакторинг
  завершён — 43 → 5 defect, 13 → 0 flips, 38 fixed, 0 new, self-diff
  171/171 на каждом шаге; остаток 5 dx = задокументированный known-bounded
  предел квантования/text-модели (не «частично завершён, осталось 5 dx»).
  Решение пользователя 10-22: **A** (принять предел) + триаж гейта
  (unknown vs known-bounded, exit=0 при unknown=0; коммит `6a3a231`).
  Механическая оговорка к A проверена численно и отвергнута по обоим
  кандидатам (см. «ИТОГ» ниже: float-est и round-lh). Дальше = Т-36a/b. Порядок по зависимостям
  (не по числу): **#0 проход соседей + floors** (вход всех измерений;
  24 деф.) → **#1 shape** (классификация → вход гейтов E/F; 3) →
  **#2 band** (2) → **#3 gateE** (2) → **#4 gateF+shape** (6) → **#5
  fontFit 1px-step** (0 после #0–#4 — отдельный контракт: шаг в px =
  читаемость, dp-метки не трогаем). Контракт на класс измерим (см.
  таблицу в DESIGN): целевой класс → 0, нецелевые не растут, новые
  flips 0. Правила: класс=PR=sweep; exit=1 — честный гейт
  (прогресс 43→…); механика px→dp и граничный сдвиг — разные коммиты;
  на d=2.25 механика = 0 flips (доказательство в дельтах d≠2.25).
  **Gate на старт #0 закрыт (10-22):** 25 model-boundary НЕ блокируют —
  горячих узлов (dialog-кнопки, nav-табы) среди них нет (проверены по
  JSON; dialog/табы verified ✓); ограничение задокументировано.
  **Стартовое состояние после flip-детектор-фикса:** 146 verified
  (103 clean / 43 defect: 13 flip + 30 dx) / 25 model-boundary /
  0 port?.
  **Progress (10-22):**
  - **#0 СДЕЛАН (`a8a9cd2`):** 43 → **14 defect** (flip 13→9, dx 30→5).
    Дельта JSON→JSON: 29 fixed, 0 new, 0 reclassification. 2.25-
    self-diff 171/171 (поведение на 225dpi не изменено). В составе:
    все 21 dx w@1.0 (pad-флоры/edge), все 3 dx w@3.5/4.0 (`ROW_
    SAME_ROW_MAX_DY=50px` → зазор 22dp > 50px на d'≥3), h/ddy@1.0,
    flip:shape 3 (корень = тот же 50px `close_row`, **не** отношения
    est — класс #1 переопределён), gateE «Уважаемые» (width). Остальное —
    в #2/#3/#4/#1/ИТОГ ниже.
  - **#2 СДЕЛАН (`c422e3a`):** band `real_h−130px→57.78dp`: 2 flip
    (Пробег/продолжительность) → 0. Self-diff 171/171.
  - **#3 СДЕЛАН (`3395998`):** gateE `±24px→10.67dp` + `8px→3.56dp`:
    1 flip (Свернуть) → 0; (E) полностью px-free. Self-diff 171/171.
  - **#4 СДЕЛАН (`22c7bae`):** gateF `96–130px→42.67/57.78dp`,
    `x>30px→13.33dp`: 6 flip (dialog «Отмена/Конечно» + 4 settings) → 0.
    Self-diff 171/171.
  - **#1 переопределён по факту:** flip:shape 3 чинтены #0 (close_row,
    не est-отношения); 2 dx h@1.5 «Быстрый холод»/«Моб. интернет» —
    **не tall ни на одной плотности** (гипотеза «tall w−16px» опровергнута
    sweep-данными); атрибуированы 10-22 (`tools/_probe_dx5.py`):
    бритвенный fit-test 1-линия/обтекание (маржа 0.00px при 2.25),
    не maxPillH (clamp не действует), не плоская конверсия.
  - **ИТОГ: 43 → 5 defect, 13 → 0 flips** (38 fixed, 0 new, 0 reclass;
    self-diff 171/171 на каждом шаге). Остаток 5 dx атрибуирован
    10-22 (см. #1/DESIGN «Итог после #4»): px-констант на дефектных
    цепях нет (аудит: px-литералы остались только в молч. гейтах
    A/B/C2/D, shape `+2px`/tall `−16px`, fontFit `fs -= 1`) —
    все 5 dx = квантование входных целых /
    предел text-модели (fit-test 1-линия на бритвенном крае ×2,
    `min(h,maxPillH)`-бритва/tie при 2.25 ×1, truncation `ic(fs·1.25)` ×1,
    int-квантование `est·2.2`+padh ×1). Механический ряд **завершён**.
  - **Вердикт A (10-22, решение пользователя). Оговорка «2 из 5 могут быть
    механическими» проверена численно — оба НЕ механика:**
    (1) w@1.0 «Deepal» — float-est == int-est **в точности при всех d**
    (sp-пересчёт даёт чистые целые); потеря — в пересчёте sp из
    заквантованной h ноды (88.89→88.0dp) + `estimateSourceWidth→int`
    **самим приложением** (mirror честный; фикс = изменение приложения,
    A/B); (2) h@4.0 «Вы получите» — `ic` ровно ОДИН раз на линию
    (`h=lines·ic(fs·1.25)+2·padv`), двойного ic и px-без-нормировки нет;
    `round` вместо truncation ломаёт self-diff на 2.25 (lh 28→29,
    h 68→70px) = смена семантики → A/B. 5 dx = known-bounded предел.
  - **Мilestone ЗАКРЫТ (10-22).** Триаже гейта (`6a3a231`): sweep делит
    unknown / known-bounded — exit=1 только при unattributed дефектах;
    5 dx в отчёте как KNOWN_BOUNDED (whitelist из 5 ключей, stale-детектор),
    25 model-boundary как unverified. Состояние: **0 unknown defects,
    5 known-bounded dx, 25 model-boundary → VERDICT: PASS, exit=0.**
    Контроли гейта: повреждённый ключ → UNKNOWN → exit=1 ✓; stale-ключ →
    предупреждение, exit=0 ✓. Свежий отчёт == закоммиченный (детерминизм ✓).
  - **Ship-гейт (когда телефон вернётся):** live A/B подтверждает
    171/171 self-diff и отсутствие визуальных регрессий → ship
    v2.10.46 (versionCode 98; весь dp-ряд в одном незапущенном билде)
    + возврат ship96 + сверка frame(1). 5 dx ship **не блокируют** —
    это известный предел, не дефект.
- **Т-36. Следующий arc после T-35 (открыт 10-22).** T-35 закрыт; эти
  задачи лечат остаток (known-bounded dx + model-boundary), а не текущий.
  - **Т-36a. Расширение text-модели — закрыть 25 model-boundary.
    КОНТРАКТ записан ДО работы (10-22, DESIGN.md «КОНТРАКТ Т-36a»): ни
    одной новой формы гейта в computeLayout (T-36a = только mirror +
    данные дампов, Java не трогается); clean не уменьшается (141 ≥ 141);
    boundary-узел → verified clean ИЛИ known-bounded с новой атрибуцией;
    «нужен гейт» = эскалация в DESIGN.md, не правка кода; оффлоун,
    телефон НЕ блокирует старт. Состояние (10-22): baseline-декомпозиция
    25 через `tools/_probe_boundary25.py` = XY(pos) ×13 (ddy: пилюля выше
    node-top, h −14…−33 — icon-row/label-ряды), W(width) ×8 (не-запиненные
    длинные заголовки notifications/settings, char-class промах 6…143px),
    W+MIX ×2, EDGE(≤line) ×2 (multiline, минус ровно 1 линия). Итерация №0
    (L-2 line-count пин в pass 2 `build_slopes`) ОТКЛОНЕНА свипом и
    откатана: v1 (floor на всех пилюлях) и v2 (floor только в wrap-зоне,
    byte-схранение 1-линовой зоны) дали ОДИН и тот же сдвиг: 25→34,
    **141→131** + 1 unknown + 2 port? (exit=2) → нарушен п.2 контракта.
    Механизм (числом): интервал L-пина строится из наблюдаемой ширины
    (avail 179), mirror wrap'ит по своей (177) + fontFit-скейлинг →
    midpoint на wrap-пороге (целевые узлы НЕ clean'елись: h −31→−29);
    slope глобален по тексту на экран → 13 clean-узлов сдвинуло через
    18 новых L-2 пинов (explore tv_title, mashina_scroll/top
    tv_main_menu_*, my_tab tvMemberTaskDesc/txt_time/tv_text,
    notifications content×2, trip_info). Вывод №0: **расширение
    per-NODE, не per-text.** Итерация №1 (per-node L-факт: `build_lpin`,
    `Spec.key0`, инжект в `compute_layout` ПОСЛЕ font-fit-стадии, class
    `model-boundary-wrap`, isolation по экрану через `run_screen(lpin=)`)
    **АППРУВИРОВАНА (10-22)**: дельта 25→14 / **141→152** (+11 boundary→
    clean) / 5→5 known-bounded (dp-байт-идентичны) / unknown 0 / port? 0 /
    flips 0 / **VERDICT PASS, exit=0**; self-diff по инварианту №1 (141+5
    байт-идентичны, 25 могут меняться): 160/171, diff = ровно 11
    перешедших (mashina_scroll help-center×2, my_tab tv_text×4 + tv_sign,
    service_deepal_grid×2, settings_car (92,1646), trip_info (508,954)).
    11 стали CLEAN, а не known-bounded (поправка формы: font = s.real_fs
    ground truth из дампа, высота точна, «4px fit-резидент» не возник;
    known-bounded-ветка `wrap` реализована для узлов с расходящимися
    fs). Остаток 14 после №1: W-класс ×8, EDGE×2, W+MIX×1,
    ddy-anchor×3. **Итерация №2 (W-класс) — PASS с частичным
    покрытием (10-23)** (контракт-блок ДО правок, `654d7ce`; форма
    уточнена baseline-пробом — DESIGN «ИТОГ №2»): relax S-критерия
    pass 1 на `wide`/`loose` (est-кап node_area, единообразно с
    width-уравнением mirror — до того узлы, где текст выигрывал у
    СУЖЕННОГО капа, не были S-пиннабельны); precheck ДО правки:
    ровно 3 S-пина по тексту, RISK=NONE (нет clean-узлов с этим
    текстом). Дельта: **14→9 mirror, 152→157 clean** (+5:
    notifications «Обновление…»×2, «Новая версия…»×2, settings
    «Управление ключами») / 5→5 known-bounded dp-идентичны / 0
    unknown / 0 port? / 0 flips / **VERDICT PASS exit=0**; self-diff
    vs `snap_iter1_225.json` 166/171, diff = ровно 5 целевых.
    Критерий «частично» (записан ДО старта) сработал: stand×2
    (notifications titleTv «Автомобиль», settings tvTopTitle —
    stand-кап `text_cap` из CJK-est ниже RU-ширины, S-пин
    overshoot +14) и tall×1 (settings tv_title «настройки
    автомобиля»: pin-пригодный — S-slope 10.881 даёт 489=obs при
    real-fs 42, но fit-stage mirror ужимает 42→32.67 —
    false-positive fit-теста) НЕ закрыты. Остаток 9: stand×2 +
    tall×1 (W-cap/T-36b) + ddy×3 (explore tv_title, my_tab
    txt_time, service_acc «Зарядка») + EDGE×2 + W+MIX×1 (service_acc
    «Частые услуги»). Дальше (нумерация 10-24): **№4 (ddy-anchor×3 + stand×2)** —
    якорь ddy и/или per-node stand-cap data; **№5 (EDGE×2)** — своя
    форма; tall×1 + данные пина (slope 10.881, settings_car
    (388,153)) — в контракт **T-36b**. Записи: DESIGN.md «КОНТРАКТ
    итерации №1» + «ИТОГ №1» + «КОНТРАКТ итерации Т-36а №2» + «ИТОГ №2».
    **Нумерация (10-24):** ddy/stand-итерация ниже переименована №3→**№4**
    (№3 занят empty-id align-итерацией), tall×1 (W-cap) — **T-36b**.
    **Итерация №3 (empty-id align, T-36a arc) — PASS оффлоун (10-23/24,**
    **контракт записан ДО правок**, `fb7b100`; DESIGN «Граница id-профиля»,
    «КОНТРАКТ/ИТОГ Т-36a №3»). Форма = ДАННЫЕ + один helper, `computeLayout`
    не тронут (контракт №3 выполнен дословно). Проб
    `tools/_annotate_emptyid_align.py` (38 empty-id нод canonical baseline,
    read-only) + layout-оракл (apktool `/tmp/deepal_res_dec`): 7
    settings-меток БЕЗ горизонтальной gravity в source = приложение START;
    render-CENTER в baseline = баг-центр overlay (его и чиним). Data
    `app/src/main/assets/empty_id_align.json` = 7 нод (key
    `CJK-текст|halfDpxhalfDp`; byte-match asset↔runtime **7/7**, f32-exact
    `Math.round`): **4 FLIP center→start** — 爱车昵称 «Прозвище машины» и
    车牌号 «Номерной знак» (находка пользователя; пиксели baseline 96/97 и
    153/155 px по бокам) + 智能手表, 钥匙管理 (та же семья) — и **3 CONFIRM
    start** (车架号, 车载娱乐流量, 3D车模, уже start в baseline — data фиксирует).
    Runtime: `resolveCentered()` (2 call sites — scan + batch-completion;
    id-несущие и не-помеченные узлы — по байту старая length-эвристика,
    математически; EMPTY-ID-FALLBACK-лог 1× на сессию на ключ, не на скан).
    Критерии: self-diff vs `snap_iter2_225.json` **171/171 инвариантны**
    (gravity-only, ни один пилюль-прямоугольник не тронут); sweep
    **157 clean / 0 unknown / 5 known-bounded / 9 mirror — PASS, exit=0**;
    live-визуал 4 флипов — **PENDING (телефон оффлайн: No route to host,**
    **10-24)**. **Ship-кандидат изменён → v2.10.47 (code 99, md5
    `8bc5bd7f06c6a8d7efae97a31ff8dba4`)**: iter-3 = runtime-изменение (не
    tools-only) → поведение HEAD уже не «89ce454»; 98/v2.10.46 снят с
    кандидатуры (его PARTIAL-A/B ниже остаётся базой общей геометрии —
    self-diff 171/171). Дальше: **№4 (ddy×3 + stand×2)** — после ship;
    T-36c (runtime-пиксельный детектор для новых экранов без baseline) —
    не раньше T-36b. Записи: DESIGN.md «Граница id-профиля», «КОНТРАКТ
    Т-36a итерации №3», «ИТОГ Т-36a итерации №3»; CHANGELOG v2.10.47.
    **Live A/B ship-кандидата v2.10.46 (code 98) — PARTIAL (10-23,
    DESIGN «Live A/B ship-кандидата»):** телефон online (Pixel 9 Pro,
    та же 960×2142@360dpi), md5 установленного = md5 кандидата, app
    запущен, логи clean (0 crash, profiles 1940). 4 экрана live
    (68 pills): `--frame1`: 66/68 verified, 64 clean, 0 port?, 2
    unknown («Моб. интернет» ddx@1.5 = T-36b-семья; my_tab — другой
    live-текст уведомления). Визуал service-grid + my_tab ✓. Блок:
    машина в ОТПУСК → нет телеметрии: Машина-top/trip_info/
    dialog_keyless недоступны → A/B не полный (нужно 171/171 + 5
    визуалов). Ship на усмотрение пользователя на PARTIAL-основании.
  - **Т-36b. Семантические tie-break (гистерезис fit-теста, min(h,maxPillH)-
    нормализация).** Кандидаты: пара h@1.5 «Быстрый холод»/«Моб. интернет»
    (бритвенный fit-test) и h@2.75 «Фестиваль». **ЗАБЛОКИРОВАНО НА ТЕЛЕФОНЕ:
    смена семантики → обязателен A/B на затронутых плотностях** (правило
    сессии; B без A/B = повторяет паттерн 2.10.40→43). Каждый фикс =
    отдельный контракт (инвариант + 0 flips на 2.25) + свой коммит + sweep +
    self-diff; после — A/B live, node остаётся в KNOWN_LIMITS до live-
    подтверждения (стale-детектор подскажет, когда снять).
 - **Т-37. Fit-to-text width (10-24/25) — ЗАКРЫТО (в продакшене с
   v2.10.48/100; ship в 107/2.10.55); формальный live A/B — см.
   «В ожидании».**
   ТЗ пользователя (на живом телефоне после №3): «все оверлеи должны быть
   размером ровно столько, чтобы поместился текст перевода» (ширина
   settings-car строки = узел-контейнер weight=1, тёмная плашка >> текста).
   Контракт ДО правок: DESIGN.md «Т-37. Fit-to-text width — ТЗ + КОНТРАКТ»
   (commit `37b0b81`). Форма: один cap в width-уравнении `computeLayout`
   (nodeWon && !stadium → min(width, max(textArea, est) + 2·padH)) + 1:1 в
   mirror; новых px-констант нет (stadium = width-независимая часть
   предиката gate-F). Гейты: **self-diff 2.25: 42/171 изменено, 129
   byte-идентичны, 0 увеличений** (42 = 12 ∩ probe-37 [cap применим] + 18
   probe-37 no-op [runtime textArea≥nodeArea — guard работает] + 30 вне
   probe-37 [пиксель-скан не видел белую полосу]; все nodeWon=True/
   stadium=False, new = max(textArea,est)+2·padH; 1 band-flip: Умные часы
   ddx 0→−32, покрыто offline); **sweep exit=0, 0 unknown** (157/5/9 →
   127 clean/4 known/40 mirror; known-limit trip_info «Deepal был с тобой»
   разрешён формой → STALE-LIMIT 5→4; 37-эксклюжн не потребовался — узлы
   легли в честный model-boundary-approx классификатор); **build
   v2.10.48/code 100, md5 91e3b8ede31402a0ff358a4c84ff39da** (aapt2:
   100/2.10.48 ✓, empty_id_align.json в assets). Live A/B (гейт 3):
   settings_car + explore + service_acc + mashina 4-кнопки + my_tab плитки,
   171/171 --frame1 + 8 CJK-floor узлов — в «В ожидании» (телефон в
   ОТПУСК с 10-23). Записи: DESIGN «Т-37 ТЗ+КОНТРАКТ» + «ИТОГ T-37»;
   CHANGELOG v2.10.48.
 - **Т-38. Profile-center data fix — «Центр сообщений» (10-25) —
   ЗАКРЫТО (в продакшене с v2.10.49/101; ship в 107/2.10.55);
   формальный live A/B — см. «В ожидании».** ТЗ (live): my_tab «Центр сообщений»
   нависает в центре узла, а приложение рисует 消息中心 влево (95..230)
   → пилюля не над текстом. Корень (не T-37): шаг 3 ошибочно классифиц.
   mixed-id `txt_title` как g:center (decompile_ids.py:159 — ANY
   explicit center ⇒ g:center; absence of gravity не голос; mixed-
   правило шага 3 предписывало НЕ заявлять g). Форма: **одно json-
   поле** view_profiles — txt_title {g:center}→{mx:1} (1 строка, ноль
   кода/px; titleTv — тоже mixed-отравлен (6/3 layouts) но удерживается
   (C2)-инсет (node w=960) → данные не трогаем, watch). Гейты:
   **frame-1 mirror: ровно 1/171 узел** (my_tab txt_title x 307→92,
   path profile→none, CJK 95..230 покрыт; остальные byte-id) +
   **self-diff pre-frame-1 171/171** (pre-frame-1 профиль не читает) +
   **sweep exit=0, 0 unknown** (инвариантен) + **build v2.10.49/101,
   md5 4c95a148ce456801bb32a2ac4cbeb6cd** (asset в APK ✓). Оффлайн:
   my_tab pill x≈92. Live A/B (гейт 5): my_tab + header уведомлений —
   в «В ожидании» (телефон в
   ОТПУСК с 10-23). Перезапись профилей (T-38b) — отдельный
   контракт. Записи: DESIGN «Т-38 ТЗ+КОНТРАКТ» + «ИТОГ T-38»;
   CHANGELOG v2.10.49.
 - **Словарь (10-25, live ТЗ): `空调` = «Климат»** (вместо
   «Кондиционер»). Одна запись dict_zh_ru.json (строка 303; другие
   ключи с 空调-пробелом не тронуты). v2.10.50/102, md5
   `cca8b058b32686e0e8d580d0f4596139`; self-diff 171/171 + sweep
   exit=0 (инвариант — словарь вне геометрии); live: вместе с
   T-37/T-38 A/B (один инсталл 102). Ship-кандидат → 102.
   CHANGELOG v2.10.50.
 - **Т-39. Empty-id align (данные) — «очистка воздуха» (10-25) —
   ФОРМА ОТКЛОНЕНА (live-falsified), откат по протоколу.** ТЗ: на
   климат-подэкране пилюля центрирована по узлу, CJK 空气净化 торчит
   90px слева (227..315 вне окна 317..653). Попытка: запись
   empty_id_align.json (контракт DESIGN Т-39 ДО правки) → build 104 →
   live: факт загружен (8 nodes, FALLBACK пропал), пилюля НЕ сдвинулась.
   Корневая причина опровергнута: resolveCentered → spec.centered →
   gravity текста ВНУТРИ окна, НЕ ddx. Откат: git checkout + 104→103
   (md5 f6b201d4… = тот же APK).
 - **Т-41. Тумблер «Полупрозрачный оверлей» — alpha 0.8 по выбору
   пользователя (10-26) — ЗАКРЫТО, live-подтверждено (v2.10.57/109).**
   «чёрный режет глаз» → пользовательский режим 0.8 ВМЕСТО «тёмного фона».
   Форма: window alpha только (1.0/0.8, константа), слой opaque в обоих
   режимах; key prefs переиспользован; live без рестарта (prefs-чтение на
   scan-цикле + updateParams-синхронизация живых окон). Gates: 171/171,
   sweep exit=0; live A/B: OFF=alpha default 1.0 + slab (26), ON=0.8 + slab
   (72) на H5 «Бонусы»; flip через UI (тап) — 32/32 окна 0.8 без рестарта;
   frames byte-в-byte; pass-through цел. FORMA отклонена (108): slab-цвет
   следовал за тумблером (0xDD → slab 97 ≠ 72).
 - **Т-40. Opaque-пилюли: TYPE_ACCESSIBILITY_OVERLAY (10-26) — ЗАКРЫТО,
   live-подтверждено (v2.10.55/107).** Корень: AOSP-кап alpha 0.8 для
   SAW+FLAG_NOT_TOUCHABLE (не переопределяется через LayoutParams.alpha —
   live-опровергнуто формами 105/106). Форма: тип окна →
   TYPE_ACCESSIBILITY_OVERLAY (trusted, кап не применяется) + one-shot
   fallback на BadTokenException. Gates: 171/171 self-diff, sweep exit=0,
   live 3 канонических семейства (Машина+Климат+Настройки авто, Мой,
   Сервис+Бонусы H5): окна ACCESSIBILITY_OVERLAY alpha=1.0, слой
   (26,26,26) opaque, CJK-fantoms ушли (A/B crop), frames byte-в-byte,
   touch pass-through сохранён (тап под пилюлей прошёл в приложение).
 - **Т-39b. (F)-гейт: сузить полосу для пустых-id label-строк с
   toggle — ЗАКРЫТО (билд 110/2.10.58; гейт 6 закрыт регрессией 113
   10-27; контракт записан ДО правки).** Измерено:
   строка [224..746]x102h (пустой id, SDK car-control) попадает в
   пиксельную полосу (F) (x>30, 0.28<w<0.65sw, h96..130, w>2est)
   по совпадению формы → (F) центрирует. Формы-кандидаты (решается в
   контракте по данным baseline: сколько nodes в (F), у каких id пустые):
   (а) (F) не срабатывает для пустых-id (id-carried кнопки диалогов —
   tvNegative/tvPositive — не затрагиваются); (б) +兄弟-toggle рядом.
   Гейты: self-diff 171/171 (pre-frame-1) + frame-1 self-diff 171/171
   + live A/B климат-экран (телефон есть). Зависимость: только после
   live A/B T-37/T-38 (ship-кандидат 103 не закрыт).
 - **Сетка сессии 10-25 (live, телефон подключён по USB-туннелю
   127.0.0.1:45939):** старый июльский билд deepal.ru.overlay v1.3
   УДАЛЁН (решение пользователя); a11y = только com.walter.overlay
   (bound «Deepal Translate»); учтена механика: install/force-stop
   сбрасывает a11y-флаг → settings put. Словарь 一键添加=«Добавить»
   live-подтверждён (103). band-гейт дивергенция (mirror data-max-y
   vs Java realDisplayHeight) → T-36b (live A/B).
- Т-26. Retune px-гейтов под вторую плотность (шаг 3). **ОТМЕНЁН (10-22):**
  второй телефон не нужен — `tools/density_sweep.py` синтезирует 8 плотностей
  из одного дампа (решение пользователя: расчёт, не снапшоты). Замена = Т-35.
- Т-34. Золотой конвейер v2 + baseline v2.10.43. Состояние:
  - источник rects пилюль = **само приложение**: `writeGoldenDumpIfArmed()`
    в `reconcile` (флаг `files/golden_capture`, троттлинг 700мс) — overlay-
    окна невидимы uiautomator И dumpsys (live-проверено);
  - `diff_golden.py` пересобран: HARD = дельта baseline→new (NODE-CHG,
    PILL-CHG «относительно своего узла», NEW/GONE), profile-модель —
    ADVISORY (вход в шаг 3, mixed-gravity); синтетика зелёная
    (базовый green, скролл=тишина, дрейф=ловится);
  - `capture_golden.sh`: SplashActivity-пуск, `trap disarm EXIT`,
    pills.json per-screen.
  - **Снято (10-17)**: baseline v2.10.43, 11 экранов,
    `tools/golden/v2_10_43_baseline/` (commit `0990d1e`). Sanity:
    self-diff = clean (0 hard); инект +12px drift на реальных данных =
    PILL-CHG пойман; живые каноны в дампе сошлись (диалог-пара
    368×102 ddx=ddy=0 fs=54, title ddx=−144, BT 292×94, Хоргос H=130).
    Находка: плавающая ON/OFF-кнопка перевода лежит в фиксированной
    зоне [826..914]×[424..512] и **перехватывает тапы** по строкам
    под ней (один тап случайно выключил перевод mid-run — вернул
    через `shared_prefs/deepal.xml` + install -r).
  - **Шаг 3 сделан (10-18)**: расширение `view_profiles.json`
    **7265 → 7282 id** по baseline (prev entries byte-identical):
    `g=center` ×10 (tv1, tvAirTile, tv_main_car_update, tab_text,
    tv_text, titleTv, txt_title, item_help_center_tv, tvNegative+btn,
    tvPositive+btn — гейт (F) id-описан), `mx=1` ×7 (tv_title,
    tv_content, tv_name, tv_num, title, content, tv_car_owner —
    mixed gravity, fallback). Рантайм читает из профиля только sp+sl
    (у 17 новых их нет) → **геометрия приложения не изменилась**
    (словарный/профильный релиз). `diff_golden.py`: модель понимает
    `btn`/`mx` (+mx в pos-теге); исправлена форма pill [x,y,w,h]→
    абсолютные углы (иначе R/B мерились от `w`/`h`, а не от края узла).
   - **Верификация 96 на устройстве (10-18→19)**: debug-96 установлен
     (versionName 2.10.44), сервис Bound, перевод ON, pills live: шрифты
     совпадают с 7282-профилем (tv_main_name sp=18.0741→fsPx 40.7,
     tv1 13.6296→30.7 — тождественно baseline-канонам).
     **Корневые причины провалов 11-экранного прогона (разобраны 10-18/19):**
     (1) `uiautomator dump` на живых 3D/карты-экранах часто выдаёт
     `could not get idle state` и **не переписывает** файл → без валидации
     уезжает leftover-дерево другого экрана (было: ~20 снимков = 47-узловое
     shop-дерево прошлой сессии). (2) a11y несёт CJK, pills — RU,
     text-сверка ложна. (3) Экран засыпает mid-run → все `input` пропадают,
     фокус намертво на суб-экране.
     **Исправлено**: `diff_golden.py` — единый текстовый домен для обеих
     сторон (оба a11y свежи **по множеству resource-id**, coverage ≥0.6 →
     CJK-деревья; иначе обе из `pills.json` node-rect, RU); инварианты
     self-diff (a11y и pills) = clean 0 hard + синтетика 4/4.
     `capture_golden.sh`: wipe `/sdcard/_g.xml` до dump, success по строке
     `UI hierchary dumped`, id-set-валидация, ×8 rertry, при неудаче
     a11y отсутствует → pills-фолбэк. Драйвер захвата: `svc power stayon`
     + `KEYCODE_WAKEUP` перед каждым шагом (экран не усыпляет), `scroll_to`
     закрывает контур по живому pill-rect (не по fling-догадке), dialog —
     «Вождение без ключа», ensure_mashina работает BACK→Main.
      **Ждёт → закрыто 10-19 (доверификация по доказательствам)**: живой
      A/B-прогон 96 против старого baseline не завершался из-за (а) бракованностей
      самого baseline (trip_info = leftover-копия mashina_scroll; baseline снят
      старой версией capture-инструмента без wipe/id-set-валидации), (б) live-W4-A
      degradoed по 5 canvas-экранам (wireless: gallery перехватил focus, 11/11 a11y
      отклонены id-set-валидацией — защита сработала, ложные деревья не запущены),
      (в) нестабильности wireless ADB. По решению пользователя вопрос закрыт
      **офлайн-доказательством** вместо гонки W4-B:
      инвентаризация 7265→7282 по ВСЕМ полям (sp/g/p/fw/sl/btn/mx): **0 из 7265
      существующих id изменён хотя бы на байт**, порядок ключей сохранён, sp
      7265→7265, sl 6626→6626, у 17 новых id нет ни sp, ни sl. Рантайм читает из
      профиля только sp (realFontSp) и sl (startLockedIds) (loadViewProfiles, л.
      237-266) → оба набора не отличаются побайтово → **поведение не может
      измениться**. Флаги g/p/fw/btn/mx рантайм игнорирует (адвизорные,
      diff-модель). Проверка автоматизирована: `tools/proof_profile_nochange.py
      <base.json> <new.json>` — exit 0 = релиз поведение не меняет, exit 1 =
      меняет рантайм (проверено: на этой паре exit 0, на намеренно-неверной — 1).
      Живой W4-A (code 95) снят и сохранён как отчёт о деградации драйвера v1;
      **W4-B (code 96, 10-20) снят тем же инструментом — деградирует ИДЕНТИЧНО**:
      шторка Notifications висела открытой (Focus=NotificationShade), глотала
      все свайпы, 0 глубоких-пильтюль в captures, a11y отсутствовал на 10/10.
      **ПРАВКА К ЗАПИСИ (10-20, W4-C разбор):** «a11y отсутствовал на
      10/10» — по большей части не шторка, а баг (g) валидатора (кавычка в
      regex → overlap всегда 0 → ЧИСТЫЕ deepal-деревья отбрасывались как
      stale). Шторка действительно была (глотала свайпы), но deletion a11y
      не требовала её: валидатор брил всё. Лог W4-B читается заново: шторка
      = потеря скролла/пилюль, валидатор = потеря a11y. Раздельные причины.
      Тем не менее **живой A/B-дедиф W4_A→W4_B: GEOMETRY (scroll-независимый
      PILL-CHG) = 0 на 4 экранах (mashina_top/shop/notifications/
      service_acc; там же nodes_moved=0) — прямой live-сигнал, что v95
      и v96 геометрически тождественны**. dialog_keyless REMOVED (W4-B
      не открыл диалог — шторка). Остальные 6 экранов =
      ENVIRONMENT (ротация live-контента explore + разные скролл-состояния
      двух деградировавших прогонов; settings_car: A-pills.json пуст по
      700мс-гонке записи — сам A-скрин показывает 16 пилюль на той же
      странице), не геометрия — классифицировано
      tools/golden_report.py. **Заключение: live-сигнал подтверждает офлайн-
      доказательство; данных-релизу clean-capture не требуется.**
      Root-cause driver зафиксирован 10-19 → **починен 10-20 (v3 = 717654d,
      v3.1 = 31ccb63, `tools/capture_retest.sh`)**: (а) `shade_ensure_closed()`
      (BACK доходит до шторки; узоры сужены до NotificationShade/keyguard,
      чтобы BACK не падал в app-окно) вшита в `drag()` — единственную точку
      всех скролл-жестов — и в `a11y_one()` (W4 сверял фокус только при grab'е:
      шторка, открывшаяся в середине, съедала весь цикл); (б) `focus_ok()`
      (фокус И дерево содержит activity) — пустые чтения различают «вне
      экрана» (drag) / «окно негодно» (ensure_main → ABORT после 3 страйков с
      печатью focus вместо 24/16 слепых итераций); (в) a11y: shade-close +
      3 попытки вместо одной (разовый негодный дамп восстанавливается).
      Liveness-проба на старте: arm над живым Mashina + ожидание реальной
      записи pills.json, self-heal (force-stop overlay → MainActivity → Deepal
      = AMS-rebind), FATAL exit 4 с точной причиной (RELEASE: run-as blocked /
      сервис unbound) вместо тихих 20 минут. v3.1: SplashActivity в
      ensure_main — ждать, не BACK (BACK по Splash отменяет transition —
      5 relaunch-циклов на W4-C-буте); screen_off_timeout — restore trap'ом на
      каждом выходе (FATAL-путь застрягивал на 30 мин).
      **Коммиты: 3 (не 2 — по разбору)**: C1 capture-фикс
      (`tools/capture_golden.sh`); C2 аудит-инфраструктура (`tools/diff_golden.py`
      + test + golden_report + noderect_match, `DESIGN.md`); C3 данные-релиз
      (`view_profiles.json` 7265→7282, `build.gradle` 96/2.10.44, `CHANGELOG.md`,
      `TASKS.md`).
      W4-C, 1-я попытка (10-20, v3): typo в аргументах запуска (версия уехала
      в runid) → exit 2 на version-check до arming флага — 0 ущерба; бут
      заодно выявил Splash-BACK-flap и timeout-leak → v3.1 (31ccb63).
      W4-C, попытка 2 (деградация, поймана ЧЕЛОВЕКОМ — пользователь смотрел
      на телефон и доложил «скролит сверху вниз и ничего не скролится, а надо
      снизу вверх»): системный разбор (f1 evidence: скриншоты артефактов —
      mashina_top==mashina_scroll по кадру; логи; офлайн-репро) дал 3 бага,
      каждый с офлайн-проверкой на реальных артефактах W4_C:
        (e) cy_of()/pill_c(): `readpills | python3 - args <<'PY'` — heredoc
            ПЕРЕБРАЛ пайп, python читал stdin=собственный текст → ВСЕ чтения
            позиций всегда пустые (лог: каждый anchor cy=?, каждый
            to_top cur=?) → скрипт слепой, а fallback тянул ПАЛЕЦ ВНИЗ
            (reveal above) при том, что целевой узел НИЖЕ (экран наверху)
            — ровно наблюдаемое «ничего не скролится». Фикс: данные по
            пайпу (stdin), код через -c.
        (f) anchor() off-screen fallback: drag -500 → drag +500 (reveal
            below); список 11 экранов всегда стартует с top, цели только ниже.
        (g) a11y-валидатор: regex брал значение resource-id ВМЕСТЕ с
            закрывающей кавычкой ('title"' != 'title') → overlap ВСЕГДА 0
            → КАЖДЫЕ ВАЛИДНЫЕ deepal-деревья (W4-C live-дамп: 38 deepal-id)
            мусорились как stale → a11y=0 на ВСЕХ 11 экранах В КАЖДОМ
            прогоне, шторка тут ни при чём. Это значит: W4_A/W4_B a11y=0 —
            тоже артефакт валидатора, не шторка. Отбракованные дампы теперь
            сохраняются a11y.rejected.attN.xml.
      Фиксы в v3.2 + **новый офлайн-регресс-гейт: tools/test_driver_units.sh**
      (без телефона: вытаскивает SHIPPED-функции дословно, гоняет на
      артефактах W4_C: cy_of=235, pill_c центральные px, anchor-фолбэк =
      DRAG 500 (поп. знаки), валидатор KEEP full-overlap + KEEP настоящий
      shop-дамп/шоп Pills + REJECT чужое systemui-дерево).
   - **СДЕЛАНО 10-20 (гибрид)**: (1) чистый 11-экранный baseline снят
     **гибридным** драйвером `tools/golden_interactive.sh` (пользователь
     вёл навигацию, скрипт — только read-only-снимки pills/a11y/overlays/
     screenshot; единственный возможный input — KEYCODE_WAKEUP при гаснущем
     экране) → `tools/golden/pre_step4_96_7282/` (committer c07535f-first
     10-20, 45 файлов): 11/11 экранов с валидными pills.json И a11y,
     прошедшим цитат-фикс-валидатор (0 rejected — впервые за историю
     проекта). Авто-драйвер (capture_retest v3.2) оставлен для будущих
     full-A/B; v3.2 зафиксировал 3 тихих бага, пойманных live (stdin-
     heredoc, направление fallback-скролла, кавычка в a11y-regex) + офлайн-
     регресс-гейт tools/test_driver_units.sh (без телефона). release
     `/tmp/opencode/ship96.apk` (md5 1f8f02ec8d5a8cfaccc4cb6b0bc97eb0)
     возвращён на устройство (install -r -d -t, тот же debug-ключ).
     (2) шаг 4 (layoutFromProfile; удаление (A)/(B)/(D) по одному релизу с
     diff'ом; (C1)/tvTopTitle — отдельный релиз). Статус на 10-21:
     **кадр (0) закрыт оффлайн, без телефона** (d5418ba, 5d7ef0e, de248f5):
     контракт шага 4 зафиксирован в DESIGN.md; аудит флагов
     (audit_profile_conflicts.py + JVM self-test 7282 id, PASS): sl∩g=0,
     g∩p=43 (долг → MIXED/px-fallback, декомпилия), g∩mx=0, btn∩{sl,p,mx}=0;
     явный AlignSource + alignFor (ProfileAlign, поведение не изменено —
     классификация только); оффлайн-проекция кадра (1)
     (step4_layout_audit.py, зеркало computeLayout по baseline): 171/171
     pills атрибутированы (0 unexplained); movers = ровно 27 INTENDED
     was-left→centered на non-header узлах (все с path 'none', 0 re-claim),
     titleTv НЕ двигается (headers byte-identical до (C1)/(C2)-релиза —
     см. усиление кадра (0) ниже); гейты (A)/(B)/(D) размещают 0 pills на
     11 канонических экранах → кадры 2/3/4 доказываются пустым diff'ом.
     **Кадр (0) усилен (10-21, 3192528)**: зеркало-порт сверено по
     множеству проекций — ВСЕ movers приходят с path 'none' (0 re-claim)
     → профиль-ветка в Java = FALL-THROUGH в КОНЦЕ !multiline-блока;
     headers (C1/C2/D) структурно не дотягиваются до неё → в кадре (1)
     нет «known mismatch mover» (titleTv тоже не двигается), и скрытых
     re-claim нет: в проекции ВСЕ 27 movers — path0='none' (банд-табы
     и (A)/(B)/(D)/(E)-пилюли несут ddx≠0 и профиль-ветку структурно
     не видят; амбивалентная my_tab/txt_content не двигается — 794≤est 816).
     **КАДР (1) РЕАЛИЗОВАН в Java, ждёт телефон
     (10-21)**: `computeLayout` — fall-through `alignFor(viewId)==
     PROFILE_CENTER` (ddx==0 && est>0 && width>est, клампы как у (A)–(E))
     ПОСЛЕ всех px-блоков; `TranslationService` передаёт alignClassifier
     в 4-арг ctor; профиль-ветка НЕ добавляет условия px — мораторий
     соблюдён; version 97/2.10.45, debug-APK собран и верифицирован
     (aapt: versionCode 97 / versionName 2.10.45). Оффлайн-гейты: mirror
     self-test 171/171 (0 mismatches — проекция = порт кода),
     `test_profile_align.sh` PASS (7281/7281 против TSV аудита),
     амбивалентная my_tab/txt_content не двигается (794≤est 816).
     **Осталось: окно с телефоном (длинный прогон, АНОНСИРОВАТЬ)** —
     `adb connect` (порт сменился: в `adb devices` сейчас 0 устройств)
     → install debug v97 → `golden_interactive.sh` (пункт 7: после
     реконнекта молчащий a11y лечит ПЕРЕУСТАНОВКА, не force-stop) →
     гибридный after-снимок 11 экранов → `diff_golden` против
     `pre_step4_96_7282` обязан перечислить ровно 27 PILL-CHG (±2px),
     0 HARD-вне них, headers вне списка. Кадр (2) (удаление (A)) —
     только после закрытия этого списка. После кадра release (сейчас
     ship96) возвращается на устройство.**

## Рабочие правила (жёсткие, из prompt.md — с 2026-10-16, до отмены.
## С 2026-10-19: применяются ретроспективно ко всему сделанному, а не только к
## новому. История не переписывается — нарушения зафиксированы, актуальное
## состояние доведено до правил).
1. **Мораторий на новые геометрические гейты — в целом, включая legacy.**
   Набор гейтов (A)–(F) + shape-классов (`standaloneRow`/`wideRow`/
   `tallIconBox`/`looseRow`/`closeRow`/`completeBlock`/`singleLineNode`) —
   **замороженный список**: не растёт, сокращается только через id-профиль
   (шаг 4 брифа). Исторические нарушения (зафиксированы, не отменены):
   (E) v2.10.40 и (F) v2.10.42 + переделка (F) v2.10.43 введены за 1–2 дня до
   формального принятия правил без id-доказательств — остаются как frozen.
2. **Один PR = одна причина.** История нарушала (смешанные геометрия+словарь):
   v2.10.30, v2.10.37, v2.10.38, v2.10.39, v2.10.40 — зафиксировано, не
   переделывается (md5 на устройстве). С коммитов W4 (2026-10-19) — разделено:
   коммит 1 = инфраструктура (tools/docs, без поведения), коммит 2 = данные
   (профиль 7282 id + версия + CHANGELOG).
3. **Golden до правки и diff после.** Релизы до 10-16 (ad-hoc device-проверки)
   задним числом не воспроизводятся; с шага 4 (layoutFromProfile) — только по
   чистому 11-экранному baseline, снятому текущим инструментом (W4-B:
   `tools/golden/W4_B_96_7282/`).
4. **Отчёты — только инварианты покрытия CJK-бокса** («пилюля X покрывает
   CJK-бокс узла Y с запасом ≥2px по каждой стороне», считается
   `diff_golden.py`). Исторические px-«хардгарды» (`4×211×64 @ y1120`,
   `292×94`, `439×69 (54,293)`) как regress-kriterium вперёд запрещены;
   в лог-записях остаются как история.
5. **Регрессия ≠ изменение** (нецелевой сдвиг = баг либо «осознанно
   расширено» в CHANGELOG). Наблюдения: v2.10.41 (нецелевой сдвиг (E),
   задокументирован), (C1) `p=20dp` vs 24dp-инсерт — известный расхождение,
   заморожено.
6. **Словарь и геометрия — разные релизы.** История нарушала (тот же список,
   что п. 2); не повторяется: W4-данные-релиз несёт только строки профиля
   (sp/sl — единственное, что рантайм читает: zero-поведение, доказывается
   A/B golden-diff 0 hard).
7. **После переподключения/перезагрузки телефона a11y-биндинг stale — лечится
   переустановкой, а не force-stop/focus-циклом** (зафиксировано 10-20,
   гибридный baseline): wireless ADB меняет порт, и после реконнекта сервис
   оставался в Enabled (и даже Bound), но reconcile молчал (watchdog ходил,
   pills.json не писался, лог пуст). force-stop + MainActivity + Splash НЕ
   лечили. Лечила переустановка той же debug-сборки (`install -r -d -t`,
   данные/consent сохраняются) — после неё liveness OK. Порядок такого
   случая: `adb devices` заново (порт сменился!) → переустановка debug-APK →
   `golden_interactive.sh start` (сам проверит run-as/translation/liveness).
   НЕ ковырять `enabled_accessibility_services` toggle'ами: off→on одной
   строки оставил сервис Enabled-but-not-Bound; строку править только
   целиком (оба сервиса), как правило сессии.
8. **Self-diff референс — в репо, не в /tmp.** `tools/golden/
   snap_preT38_225.json` (живой 171-нодовый снапшот d2.25) —
   обязательный референс `tools/_snapshot_225.py` на каждый PR.
   Закоммичен 10-29 (REVIEW): до этого gate не воспроизводился на
   fresh-clone — референс лежал в /tmp/opencode.

## Сделано

### Инфраструктура golden + аудит гейтов (v2.10.43, без изменения поведения)
- Пункт 6 из prompt.md (стартовое задание): золотая сетка безопасности,
  без которой «починил одно → сломал другое» продолжается.
- **Шаг 1** — `tools/capture_golden.sh` (11 экранов из брифа, per-screen
  a11y.xml + overlays.txt + screenshot.png + manifest.txt) и
  `tools/diff_golden.py` (модели покрытия `label`/`block`, overhang ≤2px,
  источник пилюль a11y/dumpsys/MISSING→hard-fail, node-diff). Протестировано
  на синтетике (MOVED + overhang ловятся). **Baseline v2.10.43 на
  устройство** — снято 10-17 (`tools/golden/v2_10_43_baseline/`).
- **Шаг 2** — таблица инвентаризации гейтов A–F + shape-классов в
  `DESIGN.md`: кто что обслуживает, кто покрывается профилем
  (`tvTopTitle`=[24sp,g:center,p:20]; `exit_button`={fw,sl}; 635 id уже
  g=center), что удаляется на следующем шаге после расширения профиля,
  известное расхождение (C1): 24dp-инсерт в коде vs `p=20dp` в профиле.
- **Ключевой факт**: id диалога/главного экрана (tvNegative/tvPositive/
  tv_title/tv_content/tv1/tvAirTile) НЕ в view_profiles.json (7265 id) —
  они живут на серверных/диалоговых экранах и не декомпилировались из
  layout. Это основной объект шага 3 (расширение профиля); до расширения
  гейты (E)/(F) остаются **замерзшим** fallback'ом.
- Поведение приложения НЕ изменилось; отдельный коммит («один PR = одна
  причина»).

### Т-33. Гейт (F): пилюля диалог-кнопки = сама кнопка (v2.10.43)
- User report: «оверлей всё равно выступает за границы кнопки Отмена»,
  потом «кнопку Конечно надо переделать» — та же пара кнопок, что в Т-32.
- Корень (три слоя): (а) РУ «Отмена» (24sp, 388px) шире кнопки (368px) →
  центрированная пилюля вылезала по ~10px за рамку; (б) высота button-
  пилюли шла `node + 2*padV` (134 vs 102) → выступала сверху/снизу ~16px
  (обводка кнопки по растровому замеру: x 99..467, y 1308..1404);
  (в) «Конечно» — своя маленькая центрированная пилюля 199×78 при fs=40
  (standaloneRow: пара не всегда детектится closeRow — зазор между
  кнопками) → не однородна с парой.
- Fix: в сработавшем (F) пилюля обнимает кнопку: `width = height = узел`,
  `ddy=0`, `ddx=0`, **stadium-радиус** (h/2 — кнопка стадиона, радиус 6dp
  оставлял серый на углах), `Gravity.CENTER`, шрифт = estimate (54px,
  пара однородная); при `textPxWidth > node − 2*padH − 1` шрифт садится.
  Без требования closeRow (одна половина — standaloneRow). applyBackground
  принимает радиус (кэш Long color|radius).
- **v2.10.43 (code 95, md5 `7b4f9826e718280f941795c01fe77d20`)**: live — Отмена 368×102 ddx=0
  ddy=0 fs=54, Конечно 368×102 ddx=0 ddy=0 fs=54 — user подтвердил
  «выглядит нормально»; Машина/nav/контент — по эталонам. T30LAYOUT убран.

### Т-32. Т-30 отложенные 5 и 6 + диалог-кнопки (v2.10.42)
- **(5) Тело диалога «Вождение без ключа» — полный текст вместо превью.**
  `tv_content` (846×285, CJK 5 строк = целый абзац) было 3-строчное превью с
  «…» (UGC-ветка), CJK-низ торчал непереведённым. Fixes: **completeBlock**
  (shown≈implied строк → потолок wrap `WRAP_MAX_LINES` вместо 3) + **wrapW**
  (симуляция по реальному `min(fitW,spec.width)` для tallBox, не по `fitW`).
  Результат: fs=32 wl=8 H=338 pv=false, весь текст до «…с помощью ключа.»
  вписан. Хард-гарды не падают (Хоргос/Bluetooth/UGC-путь не тронут —
  показаны разными shown/est профилями).
- **(6) Карточки «Блоки сцен».** Кнопка «Один клик, чтобы добавить»
  (узл 211×79) была 3-строчной 208px-плитой с ddy=−64 над карточкой.
  **singleLineNode** (h ≤ 1.9×font → потолок wrap 2) → fs=34 wl=2 H=106
  ddy=−13, пилюля в кнопке, CJK закрыт.
- **Кнопки диалога «Отмена»/«Конечно» центрированы.** Пара кнопок = closeRow
  → блок (A)–(E) их пропускал (закрыт `!closeRow`), CJK 取消/确定 (по центру
  кнопки) торчал за левостороннюю пилюлю (у 确定 — 定). Гейт **(F)
  dialogButton** (вне !closeRow): button 96–130px, середина экрана
  (>28%<65%), x>30, CJK<2×узел → `ddx=(node−pill)/2`. «Отмена» ddx=−10,
  «Конечно» ddx=+84 — CJK закрыт.
- **Т-30 (5,6) — ЗАКРЫТЫ.** (всё 7 пунктов Т-30 отработано за 2.10.40+2.10.42)
- **v2.10.42 (code 94, md5
  `8c208e6560dd8e99c9c6a21bf34b3b44`)**, live-проверка диалог+сцен+Машина.

### Т-31. Гейт (E) переборщил: «Автогид» (4-я колонка сетки «Сервис Deepal»)
сливался с «Карта зарядок» (v2.10.41)
- User report: «Карта зарядок залазит на другой оверлей» — секция
  «Сервис Deepal» на Машина (иконка-сетка 4×2).
- Корень: гейт (E), добавленный в v2.10.40, спалил на узле «Автогид»
  (732,651) 124w — последний в ряду (справа соседа нет): правый «отступ»
  замерялся до края экрана (lc≈86/rc≈96) → прошли и «тесный бокс», и
  баланс отступов (0.7) → ddx=−12 → пилюля 148w влево (720..868), легла
  на «Карта зарядок» (522..726) → слитный тёмный блин 522..867 (f4.png).
- Fix: (E) требует `screenMid` **безусловно** (центр узла в ±24px от 480)
  вместо `(!startLocked || screenMid)`. Цели (Включить 480 / Привязать 480 /
  заголовок диалога 479.5) не тронуты; колонки сетки (794/584/375/165) и
  левовые заголовки — не попадают. Гейт (B) не затронут.
- Проверено (trace-сборка 93): «Автогид» `mid=false lc=86 rc=96` → ddx=0;
  вся сетка ddx=0; «Включить» ddx=−77 mid=true (цель цела); сскрин clean-
  релиза: 4 РАЗДЕЛЬНЫЕ пилюли строки 1 (зазор Карта↔Автогид 6px).
- Регрессии: Машина-top 11/11 эталоны, nav 5/5, «Ещё функции» ddx=0
  (центр 452, mid=false — как и в 92).
- **v2.10.41 (code 93, md5 `28ebbde4c861f3f2329b4503fa7167db`)**, T30LAYOUT
  удалён, commit ниже.

### Т-30. Разбор 7 дефектов оверлеев/переводов от пользователя (безопасный батч 1,2,3,4,7) (v2.10.40)
- Задача (7 пунктов от пользователя, дословно см. ниже). По выбору пользователя
  shipped одним релизом **безопасный батч (1,2,3,4,7)**; **5 и 6 отложены** на
  следующий релиз.
- Словарь (1 и 7):
  - (1) `声音复刻` «воспроизведение звука» → **«Воспроизведение звука»**
    (с заглавной — was lowercase-опечатка; 1 замена).
  - (7) `泊车辅助` «помощь при парковке» → **«Парковка»** (1 замена ровно по
    lowercase-значению). `泊车代驾辅助`/`停车记忆辅助` → «Помощь при парковке»
    НЕ тронуты (другие значения). Оба проверены live на устройстве.
- Центр-в-ряду, горизонт (2 и 4) — новый гейт **(E) centeredLabel**
  в `computeLayout` (однорядные пилюри, не-тёмные зоны): узел «тесный»
  CJK-бокс (`spec.width <= est*1.35+2`), однострочная RU-пилюля шире узла
  (`width >= est >= spec.width`) и подпись сидит **мид-ряд** с большими и
  близкими по размеру отступами слева/справа
  (`min(leftClear,rightClear) >= 0.7*max(...)`), `!startLocked→см. ниже` +
  `!standaloneRow && !wideRow && leftClear>0`. Тогда `ddx=(spec.width-width)/2`
  (клампы по краю экрана + maxW).
  - Ключевое уточнение на железе: **отпустил `startLocked` для (E), но только
    при том, что сам узел сидит<center-экрана> (`screenMid`, центр узла в
    ±24px от 480)**. Флаг `sl` в view_profiles — глобальный по id (гравитация
    одного лейаута), а приложение на странице «Дом. зарядка» помещает
    `bindTips` (sl=1) по центру ряда (центр 480) — фактический лейаут экрана
    есть источник правды. А label-карточки, у которых левый отстой занят иконкой
    (`tvManagerHint`, центр 452), НЕ по центру экрана → держат якорь как и
    раньше. Покрытие гарантировано в обоих случаях: тесный бокс = CJK заполняет
    узел, пилюля (width>=est>=0.73*узел) по центру узла накрывает узел целиком.
  - «Включить» tvAir узел (434,1683) 92×68 отступы 434/426 → **ddx=−77**,
    пилюля по центру экрана 480 (замер: fill x357…604, CJK «开启» 1725…1767
    полностью под fill 1696…1789 — не торчит).
  - «Привязать» bindTips узел (390,1612) 180×53 отступы 390/382 → **ddx=−63**,
    пилюля 327…634 (центр 480).
  - Доска-гарды НЕ падают: сетка-плитки / строки-меню / ряд табов —
    `closeRow` (сосед в `ROW_SAME_ROW_MAX_DY`) исключает; левовые заголовки —
    не-сбаланс. отступы («Мой авто» 51/737=0.07, «Энергия» 337/155=0.46).
- Вертикаль (3) — гейт **(B)** для «обёрнутой» подписи, которая разрешилась
  в **одну** строку (`multiline && wrapLines==1`): она шла по multi-line-
  высоте (одна строка) и пропускала однорядный `ddy` (закрыт `!multiline`) →
  прилипала к верху узла, а низ CJK торчал. Для тесных боксов
  (`spec.width<=est*1.35+2`), где одностр. пилюля короче узла, применить
  однорядную центровку `ddy=(spec.height-height)/2` (ddy>=0 и
  ddy+height<=spec.height → пилюля внутри узла). Вставлено ПОСЛЕ
  single-line-блока и PЕРЕД row-level-центровкой.
  - «Bluetooth-ключ» tvBluetoothConnectionName узел 184×68, пилюля 198×44
    (mL=true wl=1) → **ddy=+12** → y496, по вертикали по центру (центр
    518=центр узла). Горизонтальный ddx остался 0 — центр узла x≈187 не по
    центру экрана, гейт (E) там честно не срабатывает.
- Отложено (след. релиз): (5) диалог «вождение без ключа» — в теле
  `tv_content` превью 3 строки с «…», а у CJK источника 4–5 строк → последняя
  торчит («не весь текст переведен»); фикс = полный wrap без «…» при укладке
  в блок. (6) «Блок сцен» (场景积木) — плотность карточек: пилюли
  названий/описаний пересекают CJK. **Закрыто v2.10.42 — см. Т-32** (5:
  полный wrap-блок completeBlock+wrapW; 6: singleLineNode cap=2).
- Титл диалога (бонус-кэш): tv_title 357 wide est=350, отступы 301/294
  (0.977) → (E) центр-титул диалога (часть «смещённого» вида, безвредно
  поймано).
- Регрессии (harд-проверено на сборках 103–105 и на релизе): Машина-top
  эталоны 11/11 побайтов (4×211×64 @ y1120; «Bluetooth не подключен» 292×94
  node-top ddy=0; «Кондиционер» cw=true ddx=0; «Энергия» ratio 0.46 ddx=0);
  nav 5/5 (Обзор-25/Сервис-33/Машина-39/Магазин-41/Мой-12); сетка
  «Сервис Deepal» ровная; AC/ключ/зарядка-страницы — только целевые узлы
  (diff v104→v105: только Ещё функции −52→0 откат и bindTips). Т-28-центр-
  клампы и превью-ветвь Т-29 не затронуты.
- Т-30DBG (TranslationService) и T30LAYOUT (InlineOverlayManager) — диагност.
  логи удалены из релиза (0 тегов).
- Проверка на устройстве (v2.10.40, code 92, md5 `de148efc9088990af760ee8c84cc95c8`
  == local == device): «Воспроизведение звука» и «Парковка» видны live;
  «Включить»/«Привязать» по центру экрана; «Bluetooth-ключ» по центру по
  вертикали; Машина top + nav + Сервис Deepal без изменений. См. CHANGELOG.

### Т-29. Исследовать: узкое «тело поста»-UGC → превью-капсия; вкладка «Исследовать» → «Обзор» (v2.10.39)
- Задача (report пользователя): (1) на вкладке Исследовать оверлей текста
  поста «выглядит узкой полоской, а в ней мелкий шрифт», хотя CJK-оригинал
  в 2–3 строки; (2) перевести вкладку «Исследовать» как «Обзор».
- Корень (1): узел `tv_content` 858×114 несёт ellipsized CJK-сниппет; рус.
  перевод ~435 символов не влезает ни в один читабельный однострочный шрифт,
  ветка «ниже даже базового пола одной строкой» сжимала текст до 9sp
  (полоска 901×40).
- Фикс: превью-капсия — `Layout.caption` (null = полный текст; рендерится в
  `create`/`apply`, reconcile-матчинг остаётся на полном тексте через tag),
  хелпер `truncateToLines` (модель переноса ≡ `wrapLineCount` + резерв «…»
  на строку; null, если влезает целиком / нет куда рвать / не укладывается
  в maxPillH). Ветка «ниже базового пола»: пробуем превью (профильный
  шрифт → пол, ≤3 строки, `lineBudget(maxPillH, fs)`), микро-однорядка
  остаётся последним fallback; ширина превью = fitW узла, не ширина
  плитки.
- Ошибки, снятые на железе по промежуточным сборкам: off-by-one в счёте
  строк (`lines++` до проверки предела → лишняя пустая строка, H=124→96) и
  пропавшие пробелы в превью (разделитель добавлялся только при переносе
  строки).
- Словарь: `探索` → «Обзор» (nav-пилюля (3,2021) 186×62 → (40,2020) 111×64,
  центр по иконке x=96; хардгард обновлён).
- Проверка на устройстве (code 91, md5 `105027a4aef1c87758832f48e7a41c17`
  == local == device): превью 3 строки + «…» в профильном шрифте, CJK
  накрыт (замер (51,1607) 878×72); вкладка «Обзор» видна; Машина top
  11/11 эталонов без изменений (4×211×64 @ y1120; 292×94 не сдвинулась);
  сетка «Сервис Deepal» идентична 90 (522,628 204×92; cy ровные); тегов
  дигонастики в релиз-логах — 0. См. также Т-28 (центровка/клампы) —
  превью-ветвь в них не вторгается.

### Т-28. «Карта зарядок» ниже соседей по ряду: переполнение maxPillH-клампа + guard по нарисованному прямоугольнику (v2.10.38)
- Задача (report пользователя): в Машина → «Сервис Deepal» 2-строчная пилюля
  充电地图 («Карта зарядки») находилась ниже соседних по ряду; попросили
  переименовать «Карта зарядки» → «Карта зарядок» и «Авто-гид» → «Автогид».
- Корень-1 (дефект 89, скрытый): кламп «не длиннее maxPillH»
  `yTop + ddy + height > yTop + maxPillH` — при `maxPillH == INT_MAX` (нет
  узлов ниже в колонке) `yTop + INT_MAX` переполняется в отрицательное →
  кламп ложно-истинен → `ddy = INT_MAX − 92` → `ddy>0 → ddy=0`: центровка
  молча отключалась ровно там, где зазор снизу бесконечен. Колонки сетки с
  низлежащим рядом (`maxPillH=144`) не страдали — отсюда асимметрия 628/628/651.
  Фикс: `ddy + height > maxPillH` (yTop вынесен из обеих частей).
- Корень-2 (guard-усиление): коллизия с предыдущей строкой теперь по
  **фактической нарисованной пилюле** верхнего специа (deep-pass
  `computeLayout(s, …, allowDeep=false)` — флаг как стоп рекурсии), а не по
  ноде: full-width ноды-хедеры (Сервис Deepal 858px, пилюля левая до ~404)
  больше не блокируют центровку в правой колонке; одноколоночные надписные
  соседи (数字钥匙 → «Bluetooth не подключен») блокируют по-прежнему.
- Бонусом: 2 правки словаря (`充电地图` → «Карта зарядок», `用车指南` /
  `用车指南 (%s)` → «Автогид» / «Автогид (%s)»).
- Проверка на устройстве (code 90, md5 `bd0b37e44336ca4a02674f5d5c89e39e` ==
  local == device): ряд ровный (103/313/522 @ 628 ×92, 732 @ 642 ×63; cy
  674.0/674.0/674.0/673.5); Машина top 12/12 хардгардов побайтов; «Bluetooth
  не подключен» 292×94 **не сдвинулась**; CJK покрыт, 1–2 строки читабельным
  12sp; в релиз-логе тегов диагностики 0.
- Диагностика шла через временные Log-теги (OVLROW/OVLFIN/OVLP) — все убраны
  до шипа; устройство: wireless-ADB порт сменился 46349→38341 (тот же IP).

### Т-27. Вертикальное выравнивание обёрнутых пилюль в ряду (v2.10.37)
- Задача (report пользователя): сетки иконок Сервис-таб и «Сервис Deepal»
  (Машина) — 2-строчная пилюля не на уровне с однострочными соседями
  («один ниже другой выше, смотрится некрасиво»).
- Корень: `ddy` (центровка окна по вертикали относительно ноды) применялся
  только однострочным (`if (!multiline)`) — обёрнутая пилюля прижималась к
  верхней кромке ноды, однострочные центрировались: ступенька ~8px в ряду.
- Реализация (`InlineOverlayManager.computeLayout`, блок после (C)/(D)):
  обёрнутая пилю центрируется по центру ноды, когда есть row-сосед-специ
  (`|Δy| ≤ ROW_SAME_ROW_MAX_DY`) и центрированный верх остаётся ниже фона
  предыдущей строки в колонке. Защита: не выше экрана, не длиннее `maxPillH`.
  Случай «Bluetooth не подключен» (Машина, 5px под 数字钥匙) целенаправленно
  НЕ центрируется (иначе две тёмные коробки внахлёст) — guard 292×94 intact.
- **Бонусом в том же билде:** 5 правок RU-словаря по запросу пользователя
  (家充桩→«Дом. зарядка», 哨兵模式→«Охрана», 远程视频→«Камеры», 智能出行→«Планировщик»,
  行车记录仪→«Регистратор»).
- Проверяено на устройстве (code 89, md5 `e9790f0eaad04a49b315ddfe18e08811`
  == device): Сервис — 3 ряда сетки, центры совпадают с точностью 0.5px
  (было: y 641 vs 633); Машина top 9/9 хардгардов побайтов,
  «Bluetooth не подключен» 292×94 не сдвинулась; MY 32 пилюль, сетки ровны,
  nav-табы центрированы; OVERLAYDBG в релиз-логе 0.

### Т-25. Декоплинг «геометрия от оценки / шрифт из профиля» (v2.10.36)
- Задача (из плана, после Т-24): точный sp из профиля перестал влиять на форму
  пилюли; отрисовываемый шрифт стал размером приложения («подлинное сизинг»).
- Реализация: в `computeLayout` `estimatePx` (оценка) — единственный источник
  геометрии (shape-классы + px-гейты + `est`), т.е. форма/якорь/роль пилюли
  побайтов как в estimate-only сборке (устранён coupling-баг v2.10.35-эры, из-за
  которого точный sp пересобирает shape). `textSizePx` — реальный sp из
  `view_profiles.json` (`realFontSp`, однозначный по id), иначе оценка; box и
  padH/padV сизят под реальный шрифт. Плиминг минимальный: нового поля в
  `OverlaySpec` нет, менеджер 3-арг ctor + `Map<String,Integer> realFontSp`;
  мёртвый `resolveTextSize()` удалён.
- Проверяено на устройстве (code 88, md5 `bb9cb9f96620480c26601ac598150cd4`):
  Машина 6/6 хардгардов побайтов; Сервис — `常用服务` real 18sp 236×62 (CJK
  fully covered), сетка `tv_entry_name` 12sp CJK вписан, hero 14/12sp; MY все
  строки dx=0, нав-табы центрированы (без sp → оценка); MY→Настройки
  `titleTv` 227×68 (54,327) и Настройки-автомобиля `tvTopTitle` 439×69 (54,293)
  побайтов как в 87 (real=est / без профиля); Зарядка без sp — не тронута.
  OVERLAYDBG в релиз-логе нет.

### Т-24. Gravity-left lock по однозначным id (v2.10.35)
- Задача (из обсуждения с пользователем, 2026-10-11): плотностная
  независимость левосторонней якорки. По пересчитанному аудиту
  gravity (2431 layout, «нет явного гориз. center» = left по умолчанию):
  из 58 runtime-id **49** чистые-left, 1 чистый-center (tv_entry_name),
  8 mixed (titleTv, tv_text, tab_text, tv_content, tv_time, tv_name,
  tv_num, tv_praises…) — mixed по id не различимы, для них геометрия
  остаётся arbitром (по замыслу).
- Реализация: `tools/decompile_ids.py` — флаг `hasCenter` (горизонтальный
  center в ЛЮБОМ layout) → `startLock = !hasCenter`; curated-ассет несёт
  lock-only id как `[null, {sl:1}]` (без sp) — 1940 → 7265 записей
  (6626 sl). `TranslationService` грузит `startLockedIds` (до построения
  менеджера) и передаёт в `InlineOverlayManager` (новый ctor); (Р-A)
  toolbarCentered и (Р-B) buttonCentered гатятся `!startLocked(id)`.
  (Р-C) left-inset и (Р-D) emptyCentered НЕ тронуты. Смешанные id в локе
  нет: `tvTopTitle`/`titleTv`/`tab_text`/`tv_text` центрятся где-то в
  layout'ах → остаются на геометрии.
- Устройство (Pixel 9 Pro, 2026-10-12, code 87/2.10.35, md5 1-в-1 с локальным
  d3e14e35…): лог `View profiles loaded: 1940 ids, 6626 start-locks`.
  - Машина-таб: AB-diff окон **побайтов 86==87** (15 окон, те же x/y/w/h) —
    на текущей плотности лок нулевой дельты, как проектировалось.
  - MY: все левосторонние контент-строки dx=0; **нав-табы остались
    центрированы** по иконкам (tv_text не залокен).
  - Сервис: `常用服务` «Частые услуги» **319×82** (гард, ломанный
    сизингом-по-профилю в 85-eksperiment) удержан.
  - Мой→Настройки: «Настройки» 227×68 (54,327) (titleTv — mixed, не в локе;
    (Р-C) через y<340).
  - Настройки-автомобиля: `车辆设置` **`tvTopTitle` → (54,293) 439×69** —
    флагманский id-анкор (Р-C primary) не тронут локом; empty-state
    `当日无旅程数据` центрирован (Р-D) как раньше.
- Статус: **сделано (2026-10-12, v2.10.35)**. md5 device == local,
  сервис жив, 31 пилюль на MY / 19 Сервис / 19 Naстр-авто — все штатно.

### Т-22. Встройка resource-id профилей: карта из APK + анкоринг по id (v2.10.34)
- Исходник: `deepal.com.cn.app v1.10.2 (1914)` — universal APK (все ABI),
  дан пользователем `/home/user/CB6C0BD254CC475CA2793E63CC55D384.apk`;
  декомпака `/tmp/opencode/deepal_real` (apktool d -s).
- Инструмент: `tools/decompile_ids.py` — apktool-распаковка, резолвинг
  `@dimen/drb_sp_N`/`@dimen/drb_dp_N` (3530 dimens), парсинг 2431 layout.
  Вывод: `/tmp/deepal_id_styles.json` (8169 id, полные записи),
  `/tmp/deepal_id_curated.json` (1940 id с однозначным sp: [sp, {g, p, fw}]),
  `/tmp/deepal_strings_all.json` (5436 CJK-строк — словарь и так закрывает
  `tools/extract_strings.py`, строки нужны только для проверки покрытия).
- **`sp=?` в первом прогоне — баг экстрактора**: размеры в layouts заданы
  dimen-референсами (`@dimen/drb_sp_16`), а не литералами `16.0sp`.
  Резолвинг починен.
- Ключевые id (проверено против живых a11y-нодов v2.10.32):
  - `tvTopTitle` — **24sp, center_vertical (т.е. левый якорь), paddingStart
    20dp, fill_parent**, MediumBoldTextView; 14 layouts (车辆设置/设置/
    смена ника/ОТА/…) — консистентно. Это универсальный id верхнего
    заголовка: «Настройки» (Мой→шестерёнка, (0,297) 960×129) и «Настройки
    автомобиля» (0,266) 960×123 — оба `tvTopTitle`. Текущая оценка
    estimateTextSize(129/2.25×2/3)=19sp → на самом деле 24sp; отступ
    24dp в headerContentLeft на деле 20dp из XML (px 59/55 = 24/20dp —
    объясняет разброс «59 здесь, 55 там»).
  - `titleTv` — 2 варианта: wrap_content **18sp gravity=center**
    (тёмный toolbar, carcontrol_base_basetitle*) и fill_parent **24sp**
    (collapsing bar, 4 из 7). Гравитацию даёт XML — не эвристика.
  - `tvNotifyName` 16sp / `tvNotifyDesc` 14sp (страница уведомлений).
  - `title_bar` — 83/84 вхождения fill_parent, padL 10dp (контейнер
    toolbar — маркер darkZone/toolbar-center).
  - `tab_text` 14/16/18sp center; `tv_ad_title` 17sp fill_parent;
    `txt_user_name` 22sp; `tvMemberTask` 16sp.
  - `exit_button` (btn «退出登录»): h=40dip (×2.25=90px), marginLeft/Right
    `@dimen/page_margin`=10dp.
- Ограничения: часть UI программная/адаптерная/серверная — `当日无旅程数据`
  (пустое состояние) нет ни в ресурсах, ни в smali → серверный контент,
  для таких строк остаётся эвристика (emptyCentered). Id без sp в XML
  (контент из кода/`values`-ссылок-стилей) — «amb», также эвристика.
- Предлагаемая встройка (не реализовано, ждём решения):
  1. `app/src/main/assets/view_profiles.json` — компактный curated (1940 id).
  2. `collectChineseNodes`: читать `node.getViewIdResourceName()` до recycle,
     класть короткий id в `TextNodeInfo` (service уже делает это в
     isToolbarLike — паттерн знакомый).
  3. `estimateTextSize`: профиль.sp (clamp 10–24) в приоритете, эвристика
     — fallback для неизвестных id.
  4. `computeLayout`: `grav=center` → centered=1 (заменяет гате
     buttonCentered/toolbarCentered для известных id); `padL` заменяет
     хардкод 24dp в headerContentLeft; `title_bar`/`toolBar` — жёсткий
     маркер toolbar (вместо contains("toolbar")).
  5. Неизвестные id — ноль изменений (все регресс-гарды v2.10.32 работают
     как сейчас).
- **НАЙДЕН СВЯЗ (2026-10-10, устройство, v-code 85 эксперимент):**
  «шаг 1» (font = профиль.sp по id) сам по себе **меняет геометрию пилюли**,
  потому что в `computeLayout` одна величина `textSizeSp` питает и шрифт, и
  `est` (`estimateSourceWidth`), и все shape-гейты (tallIconBox/standaloneRow/
  wideRow/looseRow). Точный, но МЕНЬШИЙ шрифт из XML пересобирает shape:
  - 常用服务 «Частые услуги» (гард **319×82** 1-строка): профиль 18sp против
    оценки 24sp → пилюля **305×80**, CJK торчит слева/справа (Y-no-cover) —
    регрессия на именованном гарде.
  - 服务权益 «Бонусы» 756×75: 20sp vs 22sp → всё ещё ОК (CJK влезает).
  - tv_entry_name сетка Сервис 12sp vs 13.3 → пилюли сдвинулись, без явного
    брейка, но форма изменилась.
  - На остальных экранах (Машина/Мой/Настройки авто/уведомления) профиль≈оценка —
    геометрия идентична (Maшина 6/6 гардов не тронулись, «Настройки» 227×68).
  Вывод: нельзя просто заменить оценку на профиль сп globally — сломает
  откалиброванные по оценке гарды. Решение пользователя: (А) декуплинг
  (геометрия/est/гейты — от оценки, ТОЛЬКО рисуемый шрифт — от профиля),
  (Б) пропустить sp и идти сразу к gravity/маркерам toolbar, (В) не встраивать sp.
  - Инфра сохранена в дереве: assets + loadViewProfiles + capture id +
    resolveTextSize (вызов пока на estimateTextSize); OVERLAYDBG пока включён
    (снять перед реальным ship). Версия сброшена на 84/2.10.32 (no-op не шью).
  - Device-проверка «безопасного» билада (estimate): Машина 6/6 хардгардов
    ровно как v2.10.32; Частые услуги 319×82; «Настройки» 227×68 (54,327);
    «Настройки автомобиля» 439×69 (54,293); notify-строки font=16/14 OK 0 issues.
    Строка загрузки в логе: `View profiles loaded: 1940 ids`.
- **РЕАЛИЗОВАНО (решение пользователя: путь «анкоринг по id»):**
  - `viewId` (короткий id) читается в `collectChineseNodes` до recycle,
    хранится в `TextNodeInfo`, прокинут в `OverlaySpec` (обе ветки:
    batch-`reconcile` + async-`showTranslation`, новый перегруженный конструктор
    и overload) → `computeLayout`.
  - (Р-C) `headerContentLeft`: primary-сигнал — `isPageHeaderId(viewId)`
    (= `tvTopTitle`, проверенный в 14 layouts как левосторонний page-header);
    `y<340` — fallback. (Р-D) `emptyCentered` исключает известный header-id.
    Изменение поведения ровно одно: `tvTopTitle`-нод при y>340 теперь
    левосторонний, а не центрированный (таких нод нет на текущем device —
    на density 2.25 правило эквивалентно v2.10.32, на другой плотности —
    устойчиво).
  - Сизинг по сп из профиля НЕ включён (связь выше): `estimateTextSize` на
    оценке; `view_profiles.json` лежит в assets как исходник для следующих
    шагов (gravity-анкоринг/декуплянг шрифта).
  - Устройство подтвердил (Pixel 9 Pro, 2026-10-11): билд code 85/2.10.33 с
    id-прокидкой: Машина 6/6 (274×76, 615×63, 4×211×64, 285×81, 410×130,
    292×94); «Настройки автомобиля» `id=tvTopTitle` → 439×69 (54,293) dx=54;
    «Настройки» `id=titleTv` → 227×68 (54,327) dx=54; Сервис «Частые услуги»
    319×82, «Бонусы» dx=0. Release-билд 86/2.10.34 = code 85 минус OVERLAYDBG
    плюс версия — ноль поведенийых дифф.
- Статус: **сделано (2026-10-11, v2.10.34)**. Release-билд 86/2.10.34 на
  устройстве: md5 device == local (397ba0d8…), сервис жив, на Машина-табе
  39 пилюль, скрин штатный. Дальнейшие шаги (по решению
  пользователя): gravity-анкоринг по однозначным id / декупянг шрифта-от-профиля
  (геометрия остаётся на оценке) / second-density retune.

### Т-21. Полный прогон: «Настройки» прилипает к левому краю + 4 дефекта позиционирования v2.10.31
- Рекомендация пользователя (2026-10-09): «оверлей с переводом "настройка"
  прилип к левому краю, надо на текст всё-таки сделать»; затем: «сделай
  прогон по всей программе, убедись, что всё корректно отображается».
- Диагностика: на полноширинном header-ноде «设置» (0,297) 960×129 CJK
  сидит с контентным отступом приложения (~24dp; пиксели: 59px здесь, 55px
  на «车辆设置»), пилюля же анкорилась в x=0. Прогон по вкладкам
  (Машина/Сервис/Мой/Исследовать/Магазин) + страницы (Мой→Настройки,
  Настройки авто, поездка, уведомления, передача данных) через join логов
  OVERLAYDBG ↔ a11y-нодов ↔ окон (скрипт /tmp/opencode/check_pills.py):
  (а) buttonCentered подхватил строки 878×53/878×45 (dx=+270/+295 — центр
  карточки, CJK слева); (б) toolbarCentered подхватил тёмный баннер
  服务权益 756×75 (dx=+138, CJK левосторонний) и заголовок 商城 909×89
  (dx=+315); (в) header «商城» попадал и в buttonCentered (h=89≥88, x=51≤60);
  (г) пустое состояние 当日无旅程数据 (0,1107) 960×106 — CJK центрирован,
  пилюля при x=0 оставляла 2 знака торчать справа.
- Итог: (Р-C) headerContentLeft — полноширинный 1-line header (x≤30,
  w≥0.95·W, y<340) — пилюля к +24dp (контентная кромка); (Р-D)
  emptyCentered — то же, но y>340 — центр по ноде; buttonCentered: h≥96;
  toolbarCentered: w>4.5×est и h<74.
- Проверено (финальный билд v2.10.32, md5 совпадает): «Настройки» →
  (54,327) 227×68 прижата к CJK; «Настройки автомобиля» → (54,293) 439×69;
  «Моя машина»/«Напоминание о ТО» dx=0; баннер 服务权益 dx=0; «Магазин»
  dx=0; пустое состояние (184,1159) 592×104 поверх центрированного CJK;
  «Выйти» по центру кнопки; закладки/сетка/«Обзор поездки» не тронуты.
- Статус: **сделан** (2026-10-10, v2.10.32), проверено на устройстве.

### Т-20. Мой → Настройки: заголовок мимо CJK, «Выйти» в левую половину, слябы «Список…»
- Рекомендация пользователя (2026-10-09): страница настроек приложения (Мой →
  шестерёнка) не покрывалась — «надо подправить оверлеи и текст».
- Диагностика (логи + пиксели): (а) toolbar-заголовок 设置 — нод прижат между
  стрелкой и иконками (x>40, y<320, CJK в 4–5 раза уже нода), приложение
  центрирует заголовок — пилюля, закреплённая за левым краем, уходила мимо
  CJK (на одной инкарнации ноды, 652×68, CJK торчал правее пилюли); (б)
  полноширинная кнопка 退出登录 (858×102) с центрированным CJK — пилюля
  «Выйти» закрывала лишь левую треть, CJK торчал справа; (в) две строки
  清单 (858×142, CJK 8 знаков в одну линию): a11y-высота завышала шрифт до
  24sp, wideRow-гейт (w>2.5×est) не срабатывал → слябы 900×142/887×164.
- Итог: (а) toolbarCentered — inset-toolbar заголовок (x∈(40, 0.6·W), y<320,
  w>2.5×est, h<96dp, не standaloneRow — карточные заголовки вроде 行程回顾
  левосторонние, не подхватываются) центрирует пилюлю по центру ноды;
  (б) buttonCentered — полноширинная кнопка (x≤60, w≥0.83·W, 1.4·font ≤ h<120)
  центрирует пилюлю по кнопке; (в) новая форма looseRow (w>1.7×est,
  h>1.8·font): кап fitW/nodeArea ≈1.35×est + высота одной строки — слябы
  стали 634×85@19.5sp и 695×66@15.4sp. Текст словарь: 个人信息收集清单 →
  «Список собираемых данных», 第三方信息共享清单 → «Список передачи данных
  третьим лицам».
- Проверено: обе инкарнации страницы (заголовок-652 и полноширинный нод
  (0,297) 960×129 — CJK слева, пилюля 227×68 накрывает корректно), «Выйти»
  по центру кнопки, «Обзор поездки» 353×85 dx=0 (не подпал под кейт (а)).
- Статус: **сделан** (2026-10-09, v2.10.31), проверено на устройстве.

### Т-15. Настройки: заголовок «Настройки автомобиля» мелким шрифтом + «…»
- Рекомендация пользователя (2026-10-09): «проблема только в оверлее с
  переводом настройки автомобиля, текст слишком мелкий».
- Причина: standaloneRow-кап est×1.4 (a11y-шрифт контейнера 960×123
  клэмпится в 24sp, est=216) сжимал 21-буквенный заголовок до ~13sp в
  335px с обрывом.
- Итог: heading floor 16sp (WRAP_DESIRED+4): если одна строка в 16sp
  влезает в колонку, кап расширяется (headingCap) и сохраняется во всех
  ветках fit. 335×55@13sp+«…» → 439×69@16sp без обрыва. «Обзор поездки»
  не тронут (одна строка в 16sp — 232px < капа 344px): 353×85 как в
  v2.10.29. Дубль пилюль 车辆设置 — toolbar-нода 184×113 (tIB, 489×82) +
  header-нода 960×123 (sR, 439×69): оба реальные a11y-нода, оба накрывают
  свой CJK — не баг.
- Статус: **сделан** (2026-10-09, v2.10.30), проверено на устройстве.

### Т-16. Словарь: короткие/капитализованные подписи
- «Авто-гид» (было «Автомобильный гид», 用车指南 + вариант (%s));
  «Моб. интернет» (было «Мобильный интернет», 流量服务); «Умные часы»
  с заглавной (было «умные часы», 智能手表); «Номерной знак» с заглавной
  (было «номерной знак», 车牌号); «Номер шасси (VIN)» (было «Номер кадра»
  — машина-ошибка переводчиков, 车架号).
- Словарь приоритетнее кэша — применяется без очистки.
- Статус: **сделан** (2026-10-09, v2.10.30), проверено на устройстве
  («Авто-гид» и «Моб. интернет» на табе Машина, «Умные часы» и «Номер
  шасси (VIN)» на странице настроек).

### Т-17. «Concierge-сервис» / «Продакт-менеджер» мелким шрифтом
- Причина: узкие closeRow-ноды 124×45/193×61, одна строка влезала только
  ~9–10sp; word-wrap симуляция не ломала слово по дефису → единственная
  строка-микротип с обрывом.
- Итог: симуляция переноса ломает после явного дефиса (UAX#14: дефис
  остаётся в первой строке; части заранее разрезаны, хвост не теряет).
  «Продакт-менеджер Deepal» 183×73@10sp+«…» → 3 строки читабельного
  шрифта; «Concierge-сервис» → 2 строки.
- Статус: **сделан** (2026-10-09, v2.10.30), проверено на устройстве
  (страница «Умные часы»: 3-строчный «Продакт-менеджер Deepal»).

### Т-18. Нижние закладки смещены вправо от иконок
- Рекомендация пользователя (2026-10-09): «Нижние закладки машина магазин
  немного смещены вправо, можно их сцентрировать относительно иконки».
- Диагностика: иконки сидят точно над центром CJK-текста (±1–2px,
  пиксельно: cx 95/287/479/670/866 vs CJK cx 96/288/480/672/864); нод —
  текстовый TextView 62×46 (или контейнер), пилюля же анкорилась в левый
  край CJK, а русское слово в 2–3 раза шире → пилюля «занимала» вправо.
- Итог: для нижней навигации (y > H−130) одиночная пилюля шире CJK-блока
  центрируется по центру блока (x + est/2), если свес помещается в
  просветы (leftClear — расстояние до левого соседа, maxW — до правого
  края). «Машина» dx=−39, «Магазин» dx=−41, «Сервис» dx=−33: центры
  пилюль совпали с центрами иконок (96/287/480/672/864 ±1px).
- Статус: **сделан** (2026-10-09, v2.10.30), проверено на устройстве.

### Т-19. «Призрачное» окно 90×90
- OBS: окно com.walter.overlay 90×90 на всех вкладках, без «ключа».
- Разбор: это собственная кнопка-TOGGLE перевода (TextView 40dp,
  mAttrs y=120dp=270px совпадает) — зелёная «ON»-кнопка в правом верхнем
  углу фото на Машина-табе. Не баг, оставляем.
- Статус: **разбрано** (2026-10-09).

## История (ранние записи)

### 1. Читабельный перевод: две строки, когда одна строка не помещается в границы кнопки/поля
- Рекомендация пользователя (2026-10-09): «пиши перевод в две строки, если
  однострочный перевод выходит за границы кнопки или поля; учитывай размер
  китайских символов (знак = 1em) — там, где CJK-фраза по размеру равна полю,
  перевод не должен мелеть до нечитабельного».
- Итоговое правило: однострочный перевод, который нужно сжать ниже ~12sp
  (цель 12sp, нижний предел 9sp), превращается в перенос на 2–3 строки
  (шаг 1px) ВНУТРИ КОЛОНКИ (fitW) — бокс узла сам по себе для читабельного
  переноса часто слишком узок. Слово без пробелов («Исследовать») не
  переносится пополам — остаётся одной строкой в пределах колонки. Пилюля
  при переносе не задевает ноду снизу: прирост высоты ≤ 75% пустой прослойки
  до ближайшей ноды (maxPillH), учтено и в симуляции переноса.
- Реализация: `InlineOverlayManager.computeLayout()` (ветка wrap + fit-блок),
  `wrapLineCount()` (симуляция переноса → число строк/0), `lineBudget()`
  (2–3 строки, от доступной высоты), константы `WRAP_DESIRED_SP=12` /
  `WRAP_FLOOR_SP=9`, `gapBelow`/`maxPillH` по siblings.
- Найденные и исправленные баги в ходе работы: (1) цикл wrap принимал
  выходной размер без проверки feasibility → «Ис/сл» в нижнем меню;
  (2) бокс wrap = min(колонка, узел) — BT не влезало в 2 строки;
  (3) бюджет строк фиксировался на базовом шрифте (мелкий шрифт давал по
  факту больше строк) → бюджет от maxPillH на каждом шаге;
  (4) высота от фиксированных 2 строк вместо фактических;
  (5) «Цифровой ключ» 292×124 залезал на BT-карточку → maxPillH;
  (6) clamp по внутреннему padding не имел пола → микршрифт 8sp → пол = floor;
  (7) гейт wrap `fs1 < 0.9×base` ложно срабатывал («Обзор поездки» 2
  строки, «Частые услуги» перенес) → гейт только `fs1 < 12sp`.
- Проверка (v2.10.29, устройство): «Bluetooth не подключен» 292×94, 2
  строки @12sp; «Порт Хоргос…» (адрес) 410×130, 3 строки @10sp (CJK-бокс
  накрыт); «Цифровой ключ» 285×81 одна строка @15sp; «Исследовать»
  186×62 одна строка; сетка плиток 211×64 и нижнее меню без изменений.
- Статус: **сделан** (2026-10-09, v2.10.29).

### 2. Корректное расположение оверлеев поверх китайских фраз
- Статус: **сделан** (проверка 2026-10-09): все 16 CJK-нод Машина-таба
  полностью покрыты пилюлями (a11y-dump + `dumpsys window`, tools/
  analyze_final.py). Перепроверено после всех переносных правок (v2.10.29)
  — regressions нет. «Призраки» CJK внутри пилюль — WMS-принудительный
  alpha=0.8 для окон FLAG_NOT_TOUCHABLE; по решению пользователя **alpha не
  трогаем**.

### 3. Сервис: «Зарядка» — пилюля слишком высокая (необязательно)
- Рекомендация пользователя (2026-10-09): короткая подпись не должна
  раздувать высоту пилюли (было 184×130 — вся плитка).
- Причина: stackedBox ложно срабатывал на 184×130 icon-card (CJK в одну
  строку у нижней кромки + иконка сверху — подтверждено пиксельно).
- Итог: tallIconBox → односторочная пилюля ~1.4×шрифта, обнимает бокс,
  gravity CENTER; шрифт плитки ограничен шириной бокса (источник 4×54px в
  184px → заголовок 42px). Проверено: «Зарядка» 198×82 (было 184×130).
- Статус: **сделан** (v2.10.29).

### 4. Сервис: «Частые услуги» — перенос в 2 строки, хотя влезает в 1
- Рекомендация пользователя (2026-10-09): если перевод помещается в одну
  строку в пределах поля — не переносить.
- Причина: та же ложная stackedBox-ветка + гейт `fs1 < 0.9×base` (см. зад. 1).
- Проверено: «Частые услуги» одна строка 319×82 (без переноса), CJK
  накрыт.
- Статус: **сделан** (v2.10.29).

## В ожидании (дополняется по мере рекомендаций)
- **ЗАКРЫТО 10-29 live-прогоном (билд 119/2.10.67, md5 `dff749b3…`,
  Pixel 9 Pro @d2.25, tunnel 192.168.4.124:44621): ФОРМАЛЬНЫЕ LIVE
  ГЕЙТЫ T-37/T-38 + trip_info-сверка + T-39c/T-39b-ре-чек + Блоки сцен
  clickable.** Снапы /tmp/opencode/live119/, pixel-чекер cjkcheck
  (spill = тёмные px <110 в node\pill, d=2, flag >40px, flags
  crop-верифицируются). Т-37: 8 floor-узлов — 6/6 видимых live чистые
  (spill 0): explore-табы, Бонусы(my_tab), Запись на ТО, Моя машина,
  Припаркован|Обновлено, tvCarName(深蓝已陪伴你 [102,1725,344,73]);
  2/8 N/A: Автогид #2 (Сервис Deepal-грид absent на live-странице) +
  Дальний маршрут (плитки зарядки — иконки без подписей, tv_entry_name
  исчезли). Regression 9 экранов (settings_car 17/17, mashina_top
  16/16, service_acc все состояния, explore 19/19, my_tab 32/32,
  notifications 19/19, climate 6/6, scenes 12/12, trip_info 22/22):
  0 реальных spill'ов. T-38: my_tab «Центр сообщений» pill
  [92,895,313,72] x=92=л-край + notifications titleTv
  [54,327,246,69] left-aligned, spill 0. trip_info-сверка «Deepal был
  с тобой»: PASS (tvCarName, spill 0; карточка 行程回顾). T-39c: оба
  tv_air_title чистые (DESIGN п.5 fix-запись); 优 sliver 5px —
  зафиксирован, T-41 0.8-вердикт пользователя не получен. T-39b-рета:
  «очистка воздуха» [224,1936,336,74] left-якорь, spill 0 (regression
  119 = поведение 110). Блоки сцен: tvAction «Добавить» clickable=True
  2/2 — **async dict-HIT-путь 9d9457a live-подтверждён** (F2-кнопка с
  словарной записью 一键添加); hug left-якорь 206×79 spill 0 (T-46/T-47
  intact). Бонус: поле clickable в golden dump live-видимо (explore:
  tv_name/label_name/tv_content=True). Наблюдения (не дефекты, в
  док): «手动»→«Руководство» dict-несогласованность (vs «自动»→
  «Авто»; контекстно «вручную»); username-pill my_tab закрывает
  entry-иконку (tap-пасс-трух цел); MemberDetails «Сообщения 0»
  clipping о л-край; «天»/优/tvTemperature «车内31.5°» — статус/
  unit-ноды без пилюль (в golden «天»-пилюли тоже нет). Сессия:
  translation была ВЫКЛЮЧЕНА (переписали prefs + reinstall того же
  APK; floating toggle создаётся только при ON — chicken-and-egg,
  в MainActivity переключателя нет). golden-флаг вооружён в сессии,
  СНЯТЬ в следующей (телефон к концу сессии ушёл из сети — no route
  to host). ОТПУСК-блок уточнён: mashina_top-данные ЖИВЫЕ
  (100km/16%, 已驻车|更新于2026-06-29, карточка trip) — блокированы
  только share-список/телеметрия.
- **ЗАКРЫТО 10-29 (билд 116/2.10.64, md5 `1a1f32f3…`): T-45, T-46,
  T-47.** T-45 (retry-кнопка ChargeStatistics): live PASS (pill
  [309,1307,342,85] внутри stadium) + регрессия-хвост закрыт прогоном
  T-47 (116: 3/3, retry-пилюля byte-в-byte 114). T-46 (кнопка
  «Добавить» Блоки сцен, 281×109 slab → 206×79): gate (F2)
  small-stadium-chip (DESIGN T-46, билд 115), live PASS — все кнопки
  hug stadium 1:1. T-47 (регрессия T-46: F2 захватил заголовок
  tvName — «овал» на названии сцены): дискриминатор = a11y
  isClickable (кнопка true, заголовок false; DESIGN T-47, билд 116),
  live PASS — заголовки = обычные пилюли (461×94 = 114-значения).
  Регрессия 1 прогон 116 — ВСЁ ПРОШЛО: mashina-top 16/16 vs ser_t0,
  share-car expanded 4/4 vs 111, ChargeStatistics 3/3, settings_car
  18/18 vs 113, F2-hug аудит = только tvAction. Остаток: T-44-состояние
  share-car (title 184×113, h=62) невоспроизводимо live (share-список
  пуст, машина в ОТПУСК) — закрыто 113-записью, код не тронут.
  Коммиты: T-46 `09d1ec3`/`d8ca64a`, T-47 `2ed56b6`/`20dd153`/ИТОГ.
- **ЗАКРЫТО 10-29 (билд 117/2.10.65, md5 `f39e6796…`): T-48.**
  (Сервис-таб: разделы Зарядка / Частые услуги / Сервисные купоны —
  разные размеры оверлеев; решение пользователя: унифицировать в
  больший, 92px-класс купона). Форма: код = расширение v2.10.36-
  декаплинга (TIB-rescale не применяется к нодам с profile-sp: IOM
  `!profileFont` + mirror, byte-for-byte), data = пара sp 18→20
  (drb_sp_20 = layout-шрифт купонного заголовка, декомпилированный
  вердикт). Оффлайн: self-diff 171/171 по новому референсу (бэкап
  `.preT48`), sweep PASS exit=0 (39 boundaries, было 40), baseline-
  сдвиг = ровно 2 целевых узла (модель догнала device-pill'ы
  dump'а). Live: слэбы 89/89/92, шрифты 45/45/44 (один класс), CJK 0
  px вне 3 пилюль, остальные пилюли byte-в-byte vs 116. Регрессия 1
  прогон: mashina-top 16/16 vs ser_t0, share-car expanded 4/4 vs 111,
  ChargeStatistics 3/3 (retry [309,1307,342,85] = 114), settings_car
  18/18 vs 113, SceneHome 12/12 (заголовки 461×94/467×94 + «Добавить»
  hug 206×79) — ВСЁ ПРОШЛО byte-в-byte. TIB+profile-sp аудит (24
  снимка 117): изменились только 2 целевых заголовка, TIB-регрессий
  0 (8 flagged-узлов = fit-path, TIB-формула их fs не даёт). DESIGN
  «ИТОГ T-48». Коммиты: контракт `1c0107f`, code+data+билд
  `5ac6368`, ИТОГ (текущий).
- **ЗАКРЫТО 10-29 (билд 118/2.10.66, md5 `0d527ee5…`): T-49.**
  (Настройки разрешений: статус «Несанкционированный» — микро-шрифт
  fs21 в 259px-колонке; решение пользователя: пара «Авторизован» /
  «Не авторизован»). Форма: data-only, `dict_zh_ru.json` 2 записи
  (已授权 → «Авторизован», 未授权 → «Не авторизован»), код не
  трогался. Корень прослежен до формулы: слово 19 символов без точек
  переноса не влезает в колонку ни при каком читаемом fs (fit-path
  IOM:880 «largest readable one-line font» → fs21 = 9sp-floor).
  Оффлайн: self-diff 171/171, sweep PASS exit=0 (39 boundaries),
  probe A/B — текущая форма = live byte-в-byte (251×38/fs21), новая
  «Не авторизован» 250×78/fs33, «Авторизован» 226×80/fs36 (полный
  16sp), «Согласованный» invariant. Live: 6 статус-пилюль одного
  класса (245×80/fs35.7 ×3 + 244×76/fs29.7 ×3, 0 micro-font'ов,
  цельный текст), CJK 已授权/未授权 + стрелка покрыты пилюлями,
  прочие 10 пилюль byte-в-byte vs 117. Регрессия 1 прогон (набор
  T-48): mashina-top 16/16 vs ser_t0, SceneHome 12/12 vs
  t47_scene116, share-car expanded 4/4 vs t42_expanded,
  ChargeStatistics 3/3 vs t47_charge116, settings_car 18/18 vs
  t44_setcar_live — ВСЁ ПРОШЛО byte-в-byte. Маршрут к экрану
  задокументирован (Мой → ⚙ (885,182) → «Настройки разрешений»).
  DESIGN «ИТОГ T-49». Коммиты: контракт+data+билд `3c81e47`, ИТОГ
  (текущий).
- **ЗАКРЫТО 10-29 (без билда): REVIEW-10-29 (ревью кода/доков на
  актуальность + мёртвый код; «все 4» группы, group 5 отложена).**
  Код: `9d9457a` — clickable через async showTranslation (13-арг.) +
  в golden dump (T-47 пункт 1; live-верификация при следующей
  сессии, самосходится reconcile ≤3s). Гигиена гейта: `7c23f25` —
  STALE KNOWN_LIMITS trip_info удалена (0 STALE-LIMIT), sync-коммент →
  `sweep_report_v2_10_66.json`, self-diff-референсы + W4_C subset
  закоммичены, .gitignore golden-правило по run-каталогам. Мёртвый
  код: `2cb3b1a` — осиротевшие конструкторы/методы/imports (Java+TS),
  зеркало (_LINE_FACTOR, wrap_line_count), 20 one-shot tools + 6
  stale PNG. Документы (текущий коммит): DESIGN ИТОГ T-40/T-43 +
  статус, TASKS статусы T-37/T-38 (ЗАКРЫТО, формальный live A/B →
  «В ожидании»)/T-39b (ЗАКРЫТО) + правило 8, CHANGELOG 2.10.58→
  2.10.66, README, prompt.md. Оффлайн после каждого кодового
  коммита: compile ✓, self-diff 171/171, sweep PASS exit=0 (4
  known-bounded + 39 mirror, 0 STALE), driver-units PASSED,
  diff_golden 4/4, profile-align 7284 ids PASS. Group 5 (px literals
  в toolbar-гейтах IOM) — отложена: нужен DESIGN-контракт + mirror
  twin + sweep (геометрический сдвиг, отдельный релиз).
- **T-39c-территория (не tasked, minor) — live-факты получены 10-29
  (билд 119/2.10.67):** «В салоне / • Воздух» (tv_air_title) ОБА
  чистые (spill 0, crop-факт; DESIGN п.5 fix-запись). Разбег
  a11y-bounds≠rendered-CJK остался — по контракту не чиним. Осталось:
  визуальный вердикт пользователя по T-41 0.8-режиму (toggle ON на
  телефоне) — не получен. Соседний 优 (air-quality, 1 символ) без
  пилюли, 5px sliver за «• Воздух» — зафиксирован (golden-референса
  по климату нет).
- **СВЕРКА trip_info «Deepal был с тобой» — ЗАКРЫТА 10-29 (билд
  119/2.10.67):** tvCarName [102,1735,318,1788] pill [102,1725,344,73]
  (hug, л-якорь), spill 0 — CJK 深蓝已陪伴你 покрыт; карточка
  行程回顾 live (машина в ОТПУСК, но trip-карточка рендерится).
- **Фулл 11-экранов телеметрия A/B:** машина в ОТПУСК/парке (не
  меняется с 10-23) — живая телеметрия недоступна; оффлайн-гейты
  закрыты.

### ЗАКРЫТО этим live-прогоном (10-27, билд 113/2.10.61, md5 `508b8469…`)
- **T-44 live (решающий) — PASS:** share-car скролленное, tvSmallTitle
  `[308,142,344,135]` (135px slab на 2 строки, зум факт: 1 строка RU)
  → **`[343,178,275,62]`** (h 135→62 = 1 строка, w 344→275, cx=480=
  node_cx centered на узле, CJK покрыт); дубля НЕТ (T-43 цел — a11y
  держит оба узла, рисуется один). ИТОГ в DESIGN T-44.
- **Объединённая регрессия (T-39b гейт 6 + T-42 гейт 4 + T-43 гейт
  4) — PASS:** share-car **expanded 4/4 byte-в-byte** с 111-gate3
  (CTA centered 480 «Добавить пользователя (0/5)», История,
  tvBigTitle, tv_empty); Машина-top **16/16 byte-в-byte** с
  current-content-offset-базой (10-26 `ser_t0`; климат в составе);
  Мой/Сервис — визуально чистые (0 poke-left / 0 missing);
  **settings_car: обе title-пилюли на месте** (`tv_title` [388,168,
  489,82] + `tvTopTitle` [54,293,424,69] — collapser-пара oy=0 не
  задета T-43 дедупом; **T-44 A/B 0/18 узлов — INERT** на экране;
  ширина-delta по empty-id rows = задокументированное T-39b-
  поведение, не регрессия).
- **T-43 `TITLE-DEDUP`:** поведение live доказано (один pill — дубль
  снят); строка session-once (`dedupLogged`), чистый grep-захват не
  детерминирован (adbd-сессии) — покрываем живым результатом, не
  строкой.
- **Анимационные масштабы** телефона: 0 → **1.0 (восстановлены)**.
- **Уже закрыто раньше (10-26/10-27):** T-39b гейты 1/2/4/5 (110);
  T-42 гейт 3 (111); T-43 live (112); T-44 оффлайн (self-diff
  171/171 + sweep PASS 8 d + 0/171 mirror-зонд).
