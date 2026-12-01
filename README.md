# KalendarzAdwentowy

Plugin na serwer **Anarchia FFA** (Paper 1.21.x, Java 21):

- **Kalendarz Adwentowy** (Normalny + Premium), odbiór co 24h (konfigurowalne), 24 dni
- GUI z tytułem **Kalendarz Adwentowy**, przyciski przełączania kalendarzy, dni jako prezenty: zielony = odebrany, żółty = do odebrania, czerwony = nieodebrany/zablokowany
- **Bon „Złota Gwiazda Adwentu”**: PPM aktywuje karnet Premium
- **Edytor administratora**: swobodne wkładanie itemów, komendy, ikony, kopiowanie dni
- **Skrzynka odbioru** na nadmiar nagród
- **Boss „Zimowy Grzmot”** (model 3D z texture packa, 3 fazy, ranking obrażeń, nagrody, zabezpieczenia areny) z pełnym panelem `/bossadmin`

## Budowanie
```
mvn package
```
Plik: `target/KalendarzAdwentowy.jar` -> do `plugins/`. GitHub Actions buduje automatycznie (`.github/workflows/build.yml`).

## Texture pack
`resourcepack/Kalendarz_Adwentowy_pack.zip` (CustomModelData na PAPER: 1001 bon, 1002-1005 przyciski, 1006-1009 dni (zielony/żółty/czerwony/czerwony-zablokowany), 2001 boss).
Wartości w `config.yml` (`models.*`) i `boss.yml` (`model-cmd`) muszą pasować do paczki.

## Szybki start
1. Wrzuć jar i paczkę, uruchom serwer.
2. `/kalendarzadmin edytor` - ustaw nagrody dni.
3. `/bossadmin arena ustaw 40` na arenie, `/bossadmin panel` - statystyki i nagrody.
4. `/bossadmin czas dodaj 18:00` - automatyczny spawn.

Wszystkie komendy: [KOMENDY.md](KOMENDY.md).

## Uwaga
Kod nie był jeszcze kompilowany ani testowany na serwerze. Jeśli `mvn package` zgłosi błąd, wklej log do Claude'a.
