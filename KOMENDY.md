# Komendy i permisje

## Gracz
| Komenda | Opis | Permisja |
|---|---|---|
| `/kalendarz` (`/adwent`) | Otwiera Kalendarz Adwentowy (Normalny) | `kalendarz.use` (domyślnie wszyscy) |
| `/kalendarz premium` | Kalendarz Premium (wymaga karnetu/bona) | `kalendarz.premium` lub bon |
| `/kalendarz skrzynka` | Skrzynka odbioru (nadmiar nagród z pełnego ekwipunku) | `kalendarz.use` |
| `/event` | Teleport na arenę bossa | `kalendarz.event` |
| PPM bonem **Złota Gwiazda Adwentu** | Aktywuje karnet Premium | - |

## Administracja: `/kalendarzadmin` (`/kadmin`), permisja `kalendarz.admin`
Typ = `normal` lub `premium`.

| Komenda | Opis |
|---|---|
| `help` | Lista komend |
| `edytor [typ]` | Edytor GUI: wybór dnia, swobodne wkładanie itemów |
| `dzien <typ> <dzień>` | Edytor jednego dnia |
| `komenda dodaj <typ> <dzień> <komenda>` | Dodaje komendę nagrody (`{player}` = gracz) |
| `komenda lista\|usun\|wyczysc <typ> <dzień> [numer]` | Zarządzanie komendami |
| `ikona <typ> <dzień> [usun]` | Ikona dnia z itemu w ręce |
| `kopiuj <typ> <dzień> <typ> <dzień>` | Kopiuje nagrody |
| `reset-dnia <typ> <dzień>` | Czyści nagrody dnia |
| `podglad <typ> <dzień>` | Wypisuje nagrody na czacie |
| `bon give <gracz\|all> [ilość]` | Daje bon Premium |
| `bon info` | Liczba graczy z Premium z bona |
| `premium nadaj\|zabierz\|sprawdz <gracz>` | Ręczne Premium |
| `resetuj <gracz\|wszyscy> [normal\|premium\|oba] [dzień\|wszystkie] [potwierdz]` | Reset odbioru: jednego gracza lub wszystkich; cały kalendarz albo od wybranego dnia wzwyż (np. `resetuj Nick premium 5` = dzień 5 i kolejne znów do odebrania). Dla `wszyscy` wymagane `potwierdz` |
| `gracz info <gracz>` | Postęp i cooldown |
| `gracz reset <gracz> [typ]` | Reset postępu |
| `gracz ustaw <gracz> <typ> <dzień>` | Ustaw liczbę odebranych dni |
| `gracz cooldown <gracz> [typ]` | Reset cooldownu |
| `gracz odbierz <gracz> <typ>` | Wymuszony odbiór (pomija cooldown) |
| `ustaw cooldown <godziny>` | Zmiana cooldownu |
| `ustaw dni <1-24>` | Liczba dni |
| `ustaw premium-perm <permisja>` | Permisja dająca Premium |
| `skrzynka wyczysc <gracz>` | Czyści skrzynkę odbioru |
| `reload` | Przeładowanie wszystkiego |
| `info` | Statystyki |

## Administracja bossa: `/bossadmin` (`/bossa`), permisja `kalendarz.admin`
| Komenda | Opis |
|---|---|
| `panel` | Pełny panel GUI (statystyki, nagrody, arena, spawn) |
| `spawn [here]` | Natychmiastowy spawn (arena lub Twoja pozycja) |
| `odlicz` | Start z odliczaniem i ogłoszeniem |
| `kill` | Usuwa bossa bez nagród |
| `status` | Stan bossa |
| `ustaw <klucz> <wartość>` | hp, damage, speed, knockback-resistance, scale, y-offset, yaw-offset, model-cmd, time-limit-min, countdown-seconds, phase2, phase3, minion-interval, minion-count, freeze-interval, freeze-seconds, icicle-interval, slam-interval, slam-radius, slam-damage, blizzard-radius, blizzard-damage, min-damage |
| `nazwa <nazwa>` | Nazwa bossa (kody `&`) |
| `model <cmd>` | CustomModelData modelu |
| `arena ustaw [promień]` / `arena promien <n>` / `arena info` / `tp` | Arena |
| `czas lista\|dodaj\|usun [HH:mm]` | Godziny automatycznego spawnu |
| `nagroda gui <top1\|top2\|top3\|udzial\|ostatni>` | GUI itemów nagrody |
| `nagroda komenda dodaj\|lista\|usun\|wyczysc <klucz> ...` | Komendy nagród |
| `ochrona <perly\|elytra\|bloki> <true\|false>` | Zabezpieczenia areny |
| `reload` | Przeładowanie boss.yml |
