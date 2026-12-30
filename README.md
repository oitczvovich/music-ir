# Музыкальный уголок · MusicIR 0.12

Один Android-пульт для усилителя Denon серии 600 (RC-1234) и CD-проигрывателя TEAC AD-850 (RC-1329). На Xiaomi 15 владелец проверил все кнопки управления на реальной аппаратуре. Интернет не нужен.

## Установка

Скачайте [MusicIR-0.12.apk](https://github.com/oitczvovich/music-ir/releases/download/v0.12/MusicIR-0.12.apk) с авторизацией GitHub. Нужны Android 8.0+ и встроенный ИК-передатчик с поддержкой 38 кГц через ConsumerIrManager. Камера нужна только для обучения. При установке через USB: `adb -s SERIAL install -r MusicIR-0.12.apk`. Запустите «ИК • Музыкальный уголок», направьте излучатель на усилитель и начните с «Тише».

SHA-256 APK: `8303898e7dd874178912b7d7943590969d970e2bc3579fba28ca65607a1a9ebb`

## Управление

Denon: тише, громче, Mute, CD, Phono, AUX и Bluetooth. Удержание повторяет команду до отпускания, максимум 8 шагов вверх или 24 вниз. CD на усилителе **выбирает вход**, а ▶ на TEAC **запускает диск**. Перед сменой источника уменьшите громкость.

TEAC: кадр NECext на 38 кГц, байты в порядке передачи, младший бит первым. Частота проверена воспроизведением, а не измерена камерой.

| CD | Байты | Метка записи |
|---|---|---|
| Стоп | `80 36 00 FF` | Stop |
| Пауза / продолжение | `80 36 01 FE` | Pause |
| Старт | `80 36 02 FD` | Play |
| Следующий трек | `80 36 05 FA` | FF |
| Предыдущий трек | `80 36 06 F9` | REW |
| Открыть / закрыть лоток | `80 36 42 BD` | Tray |

## Как получены коды

В обучении выберите источник и одну кнопку. Поднесите излучатель родного пульта к основной камере. Запустите «Захват ИК · 1/4000 · 30 с» и коротко нажимайте одну кнопку с разными интервалами. На Xiaomi 15 использовались 720p, 60 к/с, 250 мкс. Приложение сохраняет яркость строк и метаданные, а не видео: `/sdcard/Android/data/local.music.irtest/files/`. USB и кассета пока поддерживают только сбор измерений. Новые кнопки автоматически не создаются.

`diagnostics/` содержит контрольные CSV. `fragments.py` выделяет интервалы. `grid.py` привязан к геометрии Xiaomi и записи Pause `*58850.csv`. `ext_inputs.py` строит варианты совмещения по фазе, `ext.cpp` оценивает 16-битный адрес и байт команды с инверсией. `fit_pause.py` — ранняя гипотеза стандартного NEC. Победа по оценке не заменяет проверку на устройстве. См. [журнал проверок](FIELD_TESTS.md).

## Сборка и тесты (Linux)

Нужны JDK 17, Python 3, zip, Android SDK Platform 35 и Build Tools 35. Укажите ANDROID_HOME и подставьте установленную версию Build Tools. На новой машине:

```sh
mkdir -p ~/.cache/ir-sdk
ln -s "$ANDROID_HOME/platforms/android-35/android.jar" ~/.cache/ir-sdk/android.jar
ln -s "$ANDROID_HOME/build-tools/35.0.0" ~/.cache/ir-sdk/android-15
bash build.sh
```

Результат — `MusicIR.apk`. `build.sh` создаёт локальный ключ в `~/.local/share/ir-test-signing/`, если его нет. Не публикуйте ключ и пароль. Для обновления поверх релиза требуется исходный ключ. Другой ключ не подойдёт; перед удалением приложения сохраните записи.

Дополнительно для анализа нужны NumPy и g++ с OpenMP. После сборки:

```sh
g++ -O3 -march=native -fopenmp ext.cpp -o out/ext
python3 -m unittest test_ext test_fragments test_remote
python3 verify_pause.py
python3 ext_inputs.py 235 490 5 -1 | out/ext > out/scores.bin
python3 -c 'import numpy as np; s=np.fromfile("out/scores.bin",np.int32); print(hex(s.argmin()),s.min())'
```

Для контрольной паузы ожидается `0x368001` (адрес 0x3680, команда 0x01). Индекс результата — адрес, сдвинутый на 8 бит, плюс команда.

## Источники

- Профили `.ir` из [Flipper-IRDB](https://github.com/Lucaslhm/Flipper-IRDB), исходные URL внутри файлов. Для громкости и Mute используются исходные интервалы PMA-510AE. Профили других TEAC оставлены только для истории.
- Входы Denon: [таблица PMA-800NE](https://www.c4forums.com/forums/topic/32952-denon-pma-800ne-amplifier/) и [Bluetooth PMA-60/30](https://manuals.plus/m/bdcce47843044e1dfb5740bf5aacf68414a411da3b2ca0a15bf2b24354c34bb6.pdf).
- Команды CD восстановлены с оригинального пульта, не из профилей других TEAC.
