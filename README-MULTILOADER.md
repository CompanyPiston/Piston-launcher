# Pojlib multi-loader patch (Fabric / Quilt / Forge / NeoForge)

Что изменено относительно Pojlib-QuestCraft 6.0.0:

| Файл | Что сделано |
|---|---|
| `install/ForgeMeta.java`, `install/NeoForgeMeta.java` | список MC-версий и сборок, скачивание installer.jar, чтение `version.json` / `install_profile.json` |
| `install/InstallProfile.java`, `install/InstallerJar.java` | модель install_profile (processors, data, libraries) и чтение файлов из installer.jar |
| `install/ForgeProcessors.java` | распаковка maven/ из installer, подстановка `{DATA}`/`[maven]` и сохранение плана `installers/<key>.plan.json` |
| `install/LoaderArgs.java` | разбор `arguments.jvm/game` Forge/NeoForge, вынос module-path из `-cp` |
| `InstanceHandler.java` | ветка Forge/NeoForge вместо пустого `break` (раньше падала с NPE) |
| `MinecraftInstances.java` | поля `modLoader`, `loaderVersion`, `jvmArgs`, `loaderGameArgs`, `modulePath`; сборка аргументов запуска |
| `FabricMeta.java` | исправлен баг сравнения версий (`minor < newVer.major`), добавлен `getGameVersions()` |
| `Installer.java` | фикс приоритета `||`/`&`, пропуск библиотек без URL (их создают processors) |
| `ModsJson.java`, `mods.json` формат | у записи версии появилось необязательное поле `"loader"` (нет поля = Fabric) |
| `supportedVersions.json`, `APIHandler`, `API.getSupportedVersions(activity, loader)` | список версий по загрузчикам |

## Без Unity: обычное Android-приложение

* `GameActivity` (бывш. `UnityPlayerActivity`) больше не зависит от Unity: остался только ввод (контроллеры/клавиатура/мышь → GLFW), буфер обмена и размеры экрана. `unity-classes.jar` и сабмодуль `wrapper` удалены.
* Новый модуль `app/` — экран лаунчера на обычных Android Views: вход через Microsoft, выбор загрузчика и версии, имя инстанса, кнопка Install/Play. Запускается как 2D-панель Quest, а Vivecraft переводит приложение в VR при создании OpenXR-сессии (в манифесте намеренно нет `com.oculus.intent.category.VR`).
* OpenXR/EGL в Pojlib идут через `vloader.cpp` и Vivecraft, Unity в этом пути не участвует.

## Сборка в облаке (локально ничего ставить не нужно)

1. Сделайте форк https://github.com/QuestCraftPlusPlus/Pojlib на GitHub и переключитесь на ветку `QuestCraft-6.0.0` (в ней настоящие LFS-файлы `.so`; из присланного zip они не годятся — там заглушки).
2. Примените патч: `git apply multiloader-nounity.patch` (можно через веб-редактор GitHub Codespaces), закоммитьте и запушьте.
3. Вкладка **Actions → Build APK → Run workflow**. Через ~10–15 минут в **Artifacts** будет `mcvr-launcher-apk` с debug-APK.
4. Поставьте APK на шлем через SideQuest (arm64-v8a: Quest 2, 3, 3S). Приложение лежит в «Неизвестные источники».
5. `mods.json` и `supportedVersions.json` приложение берёт из вашего форка (workflow сам подставляет имя репозитория и ветку), поэтому новые версии и моды добавляются обычным коммитом.

Если сборка упадёт, пришлите лог шага «Build debug APK» — это первая сборка, на Android я её не запускал.

## Что НЕ сделано / не проверено

1. **Приложение целиком не собиралось и не запускалось на Quest.** Проверялась только компиляция новых классов установщика (без Android) и простые тесты. Код `app/` и `GameActivity` написан без компилятора Android.
2. **Запуск processors Forge/NeoForge.** HotSpot в одном процессе Android создаётся один раз (его занимает игра), поэтому шаги из `installers/<key>.plan.json` нужно гонять в отдельном процессе: `Service` с `android:process=":forgeinstall"`, который для каждого шага вызывает `VMLauncher.launchJVM("-cp", step.classpath, <Main-Class>, step.args...)` и после успеха создаёт `installers/<key>.done`. Пока лаунчер скачивает Forge/NeoForge, но запуск честно блокирует сообщением.
3. **VR-мод под Forge/NeoForge.** Vivecraft-форк QuestCraft с OpenXR есть только под Fabric. Для Forge/NeoForge добавьте свой билд в `mods.json` записями `{"name":"1.20.1","loader":"Forge","coreMods":[...],"defaultMods":[]}`. Списки Forge/NeoForge в `supportedVersions.json` — заготовка. Quilt использует записи Fabric.
4. Для игры по-прежнему скачиваются внешние части: JRE (`QuestCraftPlusPlus/android-openjdk-build-multiarch`) и Vivecraft/моды из `mods.json`. Нужна лицензионная Minecraft: Java Edition.

## Лицензии
Pojlib — LGPL-3.0; LightThinWrapper — PolyForm Shield (см. README); Vivecraft и моды — свои лицензии. Форк нужно публиковать с исходниками. Название приложения `McVR Launcher` и `applicationId` `org.mcvr.launcher` — замените на свои.
