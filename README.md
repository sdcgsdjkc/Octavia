<div align="center">

# Octavia

**Пульт StarLine для Android: охрана, автозапуск и состояние машины на одном экране**

Kotlin · Jetpack Compose · Material 3 · Android 8+

<img src="docs/renders/car/car_front.png" width="560" alt="Skoda Octavia">

</div>

---

## Что это

Неофициальный клиент сигнализации StarLine, сделанный под одну машину (Skoda Octavia A7).
Всё на одном экране без подменю: машина с открытыми дверями, капотом и багажником, температура салона и двигателя, заряд АКБ, баланс SIM и крупные кнопки команд.

## Возможности

| | |
|---|---|
| 🔒 **Охрана** | Постановка и снятие, подтверждение опасных команд отпечатком пальца или PIN |
| 🔥 **Автозапуск** | Запуск и остановка двигателя, статус прогрева |
| 🚗 **Состояние** | Двери, капот, багажник, аварийка, температура салона и двигателя, АКБ, баланс |
| 🚨 **Тревоги** | Мгновенные уведомления со звуком: приложение читает уведомления StarLine и показывает причину тревоги |
| 📍 **Карта** | Где стоит машина, маршрут до неё |
| 📜 **События** | Журнал за последние дни |
| 🧩 **Виджеты** | Маленький и средний виджет на рабочий стол |
| 🎨 **7 дизайнов** | Графит, Приборная панель, Минимал, HUD, Бенто, Ретро-LCD, Спорт; светлая и тёмная темы |
| 🔋 **Бережно к лимиту** | Опрос подстраивается под суточный лимит API StarLine |

## Дизайны

<table>
<tr>
<td align="center"><img src="docs/renders/design_graphite_dark_normal.png" width="200"><br>Графит</td>
<td align="center"><img src="docs/renders/design_dashboard_dark_normal.png" width="200"><br>Приборная панель</td>
<td align="center"><img src="docs/renders/design_minimal_light_normal.png" width="200"><br>Минимал</td>
<td align="center"><img src="docs/renders/design_hud_dark_normal.png" width="200"><br>HUD</td>
</tr>
<tr>
<td align="center"><img src="docs/renders/design_bento_dark_normal.png" width="200"><br>Бенто</td>
<td align="center"><img src="docs/renders/design_lcd_dark_normal.png" width="200"><br>Ретро-LCD</td>
<td align="center"><img src="docs/renders/design_sport_dark_normal.png" width="200"><br>Спорт</td>
<td align="center"><img src="docs/renders/design_graphite_light_normal.png" width="200"><br>Графит, светлая</td>
</tr>
</table>

## Тревога

<table>
<tr>
<td align="center"><img src="docs/renders/home_alarm_door.png" width="200"><br>Открыта дверь</td>
<td align="center"><img src="docs/renders/design_dashboard_dark_alarm.png" width="200"><br>Приборная панель</td>
<td align="center"><img src="docs/renders/design_lcd_dark_alarm.png" width="200"><br>Ретро-LCD</td>
<td align="center"><img src="docs/renders/design_sport_dark_alarm.png" width="200"><br>Спорт</td>
</tr>
</table>

## Экраны

<table>
<tr>
<td align="center"><img src="docs/renders/home_all_open.png" width="200"><br>Всё открыто</td>
<td align="center"><img src="docs/renders/home_engine.png" width="200"><br>Прогрев</td>
<td align="center"><img src="docs/renders/home_confirm_disarm.png" width="200"><br>Подтверждение</td>
<td align="center"><img src="docs/renders/events.png" width="200"><br>События</td>
</tr>
<tr>
<td align="center"><img src="docs/renders/onboarding_1_mode.png" width="200"><br>Первый запуск</td>
<td align="center"><img src="docs/renders/onboarding_2_design.png" width="200"><br>Выбор дизайна</td>
<td align="center"><img src="docs/renders/settings.png" width="200"><br>Настройки</td>
<td align="center"><img src="docs/renders/map.png" width="200"><br>Карта</td>
</tr>
</table>

## Виджеты

<table>
<tr>
<td align="center"><img src="docs/renders/widget_medium.png" width="420"><br>Средний</td>
<td align="center"><img src="docs/renders/widget_small.png" width="200"><br>Маленький</td>
</tr>
</table>

Остальные скриншоты лежат в [`docs/renders`](docs/renders). Их рисуют тесты (Robolectric + Roborazzi) на демо-данных.
Рендеры машины во всех состояниях лежат в [`docs/renders/car`](docs/renders/car). Номера на картинках размыты.

## Сборка

Нужны JDK 17 и Android SDK 34.

```bash
./gradlew -Dorg.gradle.java.home="$JAVA_HOME" assembleRelease
./gradlew -Dorg.gradle.java.home="$JAVA_HOME" testDebugUnitTest   # тесты + рендеры в app/build/render
./make-apk.sh                                                      # релиз с подписью v1+v2+v3 (для установщика Xiaomi)
```

Ключи и пароли в репозиторий не входят. Положите их в `local.properties`:

```properties
sdk.dir=/путь/к/Android/sdk

# StarLine (developer.starline.ru)
starline.appId=
starline.secret=
starline.login=   # можно оставить пустым: тогда при запуске будет экран входа
starline.pass=
```

После правки `local.properties` выполните `./gradlew clean`: значения попадают в `BuildConfig` во время сборки.
Для релизной подписи нужен свой `keystore/keystore.properties` с файлом ключа.

## Безопасность

Приложение управляет настоящей машиной. Опасные команды (снятие с охраны, запуск двигателя) спрашивают подтверждение, а непроверенные команды API убраны.
