# SWEM Horse Manager 0.1.0 (этап 1)

Статус: импортер ZIP протестирован отдельно (test/ImporterTest.java).
Мод целиком ещё не компилировался с Forge и в игре не проверялся.

## Сборка на GitHub
1. Загрузите содержимое этой папки в репозиторий (вместе с папкой .github).
2. Вкладка Actions → build → дождитесь зелёной отметки.
3. Скачайте артефакт SWEM_Horse_Manager, внутри лежит .jar.

## Установка
Minecraft 1.18.2, Forge 40.2.0 или новее, SWEM 1.4.6 и его зависимости
(GeckoLib, playerAnimator), SWEM Addendum 1.1. Положите .jar в папку mods.
В мультиплеере мод нужен серверу и клиентам, ZIP с окрасами — каждому клиенту.

## Использование
H — меню. «Открыть папку ZIP» → положите архивы → «Импорт и обновление».
Выберите породу и окрас, нажмите «Призвать» (творческий режим или оператор).
Перетаскивание — вращение, колесо — масштаб.

## Пример ZIP
    my_coats.zip
      arabian/bay.png
      pegasus/sky.png
      pegasus/sky_wings.png
      steed_foal/foal_bay.png

Папки пород: american_quarter_horse, arabian, breton, donkey, fjord, friesian,
irish_draught, kladruber, knabstrupper, marwari, mule, mustang, pegasus, shire,
thoroughbred, turkoman, warmblood.

## Пока нет
Новых пород с собственной моделью, удаления пород и окрасов из меню,
проверки наличия ресурсов у клиента.
