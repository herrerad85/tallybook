---
title: Usage guide
nav_order: 1
---

# Tallybook usage guide

Tallybook tracks what you spend and earn, wallet by wallet, on your own phone. This page takes each part of the app in the order you are likely to meet it. Quick answers are in the [FAQ](FAQ.md), and the import file layout is in [CSV import format](CSV.md). Opening or saving a new transaction from Tasker or another automation app is covered in [Adding transactions from another app](AUTOMATION.md).

Most screens open from the navigation drawer, reached from the icon in the toolbar. **Settings, User interface, Drawer entries** hides sections you never use. Transactions and Settings always stay.

In any editor, Back or the arrow in the toolbar closes it straight away when nothing changed. When something did, it asks **Discard changes?** first, and **Keep editing** takes you back to what you typed.

## First launch and wallets

The first screen asks whether this is your first time. **First time** shows a short introduction and then opens **New wallet**. **Restore backup** opens the backup services instead. Once the first wallet is saved, the app adds a starter set of categories.

A wallet has a name, a currency, an **Initial amount** and an optional **Group**. To switch wallets, open the navigation drawer and tap the wallet name at its top. The drawer swaps its sections for your wallets, grouped under their group names. Tap one to make it current. Most screens show only the current wallet.

- The last entry, **Total**, adds up every wallet that has **Show this wallet in the total count** ticked.
- When your wallets use more than one currency, Total shows a separate figure for each. Pick a **Main currency** in **Settings, Utilities** to see one converted figure instead. If a rate is missing, Total keeps the separate figures, and while Total is the current wallet the drawer names the currency that has no rate. Income, expenses and charts are never converted.
- **Manage wallets**, at the bottom of the list, is where you edit, sort, archive or delete wallets. An archived wallet leaves the drawer but still counts toward Total.

## Adding a transaction or a transfer

On **Transactions**, the round + button opens **New transaction** on the Transactions tab and **New transfer** on the Transfers tab. A transaction needs a category, a date and a wallet. A transfer moves money **From** one of your wallets **To** another, with an optional **Tax**. The category decides whether money comes in or goes out, which is why the keypad refuses a minus sign ([FAQ](FAQ.md)).

<img src="images/receipt-photo.png" width="270" alt="The paperclip menu in the transaction editor">

- A transaction or a transfer dated in the future shows at the top of its list with a calendar icon. The balance leaves it out until its date arrives, and the app says so when you save.
- Long press the Tallybook icon on your home screen for **New transaction** and **New transfer** shortcuts.
- After two characters of a description, the transaction editor suggests up to five you have used before, the most used first.
- The paperclip in the toolbar of either editor attaches a file. **Take photo** opens your camera app and attaches the picture, and **Choose file** picks one already on the phone. **Take photo** is missing when no camera app is installed.

## Splitting a transaction

One receipt can cover several categories. In **New transaction**, or when you edit one, **Split into categories** adds a part. Pick its category, then its amount, and add more parts the same way with **Add a part**. Tap a part to change its category, amount or note, or to remove it.

<img src="images/split.png" width="270" alt="A receipt split into two parts, with the remainder under Groceries">

- The category you picked for the transaction stays its main category. Whatever the parts leave of the amount is the remainder, and it stays under the main category. The **Remaining under** line shows it as you go.
- The amount is still the whole receipt, so wallet balances and totals count it once. A part needs an amount above zero, the parts cannot add up to more than the amount, and every part has to be of the same type as the main category, income or expense.
- The transactions of a category, a category budget and the Overview by category count only that category's share of the receipt. Open the transaction to see every part and the remainder.
- In the lists a split transaction has a split icon after its category name.
- Only a plain transaction can be split. Transfers, debts, savings, models and recurrences cannot.

## Categories

**Categories** has three tabs, Incomes, Expenses and System. The + button adds a category, and **Sort** in the toolbar reorders them.

<img src="images/category-move.png" width="270" alt="Deleting a category that transactions use offers to move them">

- A category can have a **Parent category** of the same type, one level deep only.
- **Settings, Utilities, Automatic categories** fills in the category of a new transaction when its description contains a rule's text, ignoring case. A category you picked yourself is never replaced.
- You can also make a rule while you enter a transaction. Once its description has three characters, the category picker shows a box to always give descriptions containing that text the category you pick. The rule is added when you save the transaction.
- After you save a rule in **Automatic categories**, or add a word while editing a category, the app offers to apply it to the past transactions it matches. **Undo** in the message that follows puts them back.
- Editing a saved category lists the words that pick it, where you can add, change or remove them. These changes are kept even if you leave without saving the category. Adding a word that already picks another category moves it here.
- Deleting a category that transactions, budgets, recurrences or models use offers to move them to another category of the same type, then deletes it. A category with subcategories, or one a split transaction uses as a part, still cannot be deleted.
- To change an icon, tap it in the editor. The icon list has **Use an emoji** and **Change background color** in its toolbar. Wallets and other items with an icon work the same way.

## The transactions list and the day strip

**Transactions** is the start screen, and Back returns to it. It lists the current wallet's transactions in periods, each under a header with its totals. **Settings, User interface, Grouping** sets the period length. Tap a transaction for Edit, Delete and, in its menu, **Duplicate**. Tap a header for charts ([FAQ](FAQ.md)), or its arrow to fold the period away.

<img src="images/calendar-day.png" width="270" alt="The calendar with the day's transactions and total"> <img src="images/hide-amounts.png" width="270" alt="The transactions list with Hide amounts on">

- Long press a transaction to start a selection, then tap more. The toolbar offers **Delete**, **Move to wallet** and **Change category** for all of them. The two sides of a transfer cannot be selected.
- Swipe a transaction to the right to delete it, with **Undo** in the message that follows. This works in the calendar and in search results too, but not while a selection is open. The two sides of a transfer cannot be swiped.
- **Hide amounts**, the eye in the toolbar, shows amounts across the app as •••• until you tap it again. Editors, the Converter and exports still show the real numbers.
- **Settings, User interface, Show the balance after each transaction** puts the wallet's balance beside each transaction that counts toward it. It is off until you turn it on, and it shows for a single wallet, not for Total.
- **Calendar** in the toolbar opens a month row above a day strip. Days with transactions are marked, and tapping a day lists them under a header with the day's total.
- A clock next to the category name means the transaction is not confirmed. It counts toward balances and budgets only after you open it, tick **Confirmed** and save. A calendar means its date is still ahead.

## Recently deleted

Deleted transactions and transfers stay in **Recently deleted**, near the bottom of the navigation drawer, for 90 days. Tap one to **Restore** it or **Delete forever**. **Empty all** in the toolbar deletes everything in it for good.

<img src="images/recently-deleted.png" width="270" alt="Recently deleted with Restore and Delete forever">

## Search

**Search** is in the toolbar of **Transactions**. You build a search from criteria: Category, Text, People, Status, Wallet, Amount and Date.

<img src="images/search.png" width="270" alt="A search for a word, with the result count and total">

- Text looks in the description, note, event and place.
- The **All** chip means every criterion must match. Tap it for **Any**, where one is enough.

## Overview

**Overview** shows the current wallet's money period by period. **Advanced settings** in its toolbar sets the dates, the grouping, and whether it shows **Cash flow** or one **Category**. Tapping a period opens the same charts as a transactions header.

- Swipe the chart for more. The first page draws each period's incomes and expenses, and the last one draws your balance at the end of each period.
- **Compare months** in the toolbar menu puts two to six months side by side, with a row for each category. **Change** is the newest month against the average of the earlier ones. While the newest month is still running, that average counts only the same days of the earlier months. Tap an amount to see its transactions.

## Budgets

**Budgets** has two tabs, Running and Expired. A budget has a **Type** (Incomes, Expenses or Category), dates and wallets.

<img src="images/budgets-menu.png" width="270" alt="Running budgets with the Sort and Show last 3 periods menu"> <img src="images/budget-detail.png" width="270" alt="An Expenses budget with its category budgets and spent per day">

- Tick **Repeat this budget** and pick a **Recurrence**. When a period ends, the app opens the next one with the same settings, and the old period stays under Expired.
- While **Repeat this budget** is ticked, the editor shows the average the budget counted over its last 3 periods. Tap it to use it as the limit. It is hidden while **Use the category budgets inside it as the limit** is ticked and when those periods counted nothing.
- One budget can cover several wallets if they share a currency.
- An Expenses budget shows a **Category budgets** row with the limits of the category budgets inside it added up. A category budget is inside when it has the same start and end days, covers no wallet outside the Expenses budget, and has only expense categories. A Groceries budget is left out when Groceries sits under Food and a Food budget on the same wallets already covers it.
- Under the total, the row lists each category budget it counted, with its limit. **Not in a category budget** adds up what the Expenses budget counted that none of them covers, such as a category with no budget of its own. It is hidden at zero.
- Tap the row to make that total the limit. To keep the limit equal to the total as category budgets change, tick **Use the category budgets inside it as the limit** in the editor.
- An Expenses budget also counts money lent, debt payments, interest paid, savings deposits, transfer fees and transfers to a wallet outside the budget. No category budget can cover those, so a limit set from the total can show over. After you save with the box ticked, unticking it keeps the total as the limit and does not bring back the one you typed.
- An Expenses budget, or a category budget on expense categories, turns its bar amber once 80% of the limit is used and red once it goes over. On the Running tab, those over their limit come first, then the rest by how much of the limit is used, most first.
- That order is **Most used**, the default. **Sort** in the toolbar menu of the Running tab switches it to **End date**, soonest first.
- Once one of those goes over, its card says **Over by** and the amount over, where it otherwise says **Available**. While it is running and under its limit, **Left per day** is the money left divided by the days it has left.
- Tap a budget to open it. On an expenses budget, **Spent per day** is what it counted divided by the days from its start to today, or to its end once it has ended.
- On the Running tab, a repeating budget's card shows a bar for each of its last 3 periods, with the date each one started and **Last 3 periods** beside them. The thin line is today's limit, and on an expenses budget a bar above it is red. Long press a bar to see the amount. The bars show once at least one of those periods counted something. **Show last 3 periods** in the same toolbar menu turns the bars off and on.

## Savings

**Savings** has two tabs, Running and Completed. A saving is a goal amount, with **Deposit** and **Withdraw** on its card. Spending from one is in the [FAQ](FAQ.md).

- Once a saving reaches its goal, its card offers **Withdraw everything** instead.

## Debts

**Debts** has two tabs, Debt for money you owe and Credit for money owed to you. The + button creates the kind on the tab you are viewing. Cards offer **Pay** and **Pay in full**, or **Receive** and **Receive in full**.

- Saving a new one asks whether to add a master transaction. Yes records the borrowed money arriving in the wallet, or the lent money leaving it. No leaves the balance alone.
- A transaction you enter yourself can count toward a debt too. Pick it in the **Debt** field of the transaction editor, and the transaction keeps its own category. An expense pays down a debt you owe and an income adds to it, and for a credit it is the other way around. The field shows only when a debt or credit in the wallet's currency is not archived, and a split transaction cannot use it.
- Saving a payment that goes over what is left asks whether to open a credit for the extra, or a debt when it is a credit that received too much.
- Each tab lists the ones still open first, then **Completed** for those paid in full, then **Archived**. An archived one stays under **Archived** however much of it is paid.
- **Show finished only** in the toolbar hides the open ones on both tabs.

## Recurrences

**Recurrences** has two tabs, Transactions and Transfers. You fill one in like a transaction and set its **Recurrence**. When one comes due, the app adds it and tells you in a notification.

- Deleting a recurrence keeps the transactions it already added.

## Models

**Models** saves a transaction or transfer you enter often. **Add** on its card saves it at once, dated now, with **Undo** in the message that follows. **Edit** opens a new entry filled in from it, to change before saving.

## Events

**Events** has two tabs, Running and Completed. An event has a **Start date** and **End date**. Link a transaction by picking the event in its **Event** field. **Show transactions** in an event's toolbar lists them.

## Places

**Places** lists the places you attach to transactions, and **Map** in its toolbar shows them. In a place's editor, the icon beside **Address** picks the spot on a map.

- Maps load from the default OpenStreetMap servers. **Settings, Utilities, Tile server** takes another https tile server.

## People

**People** lists who you attach to transactions. A person's toolbar has **Show transactions**, and its menu has **New transaction**, which opens one with that person already added. When someone has an open debt or credit, a line above their transactions and on their page says what they owe you or you owe them across all wallets, and tapping it opens those debts.

## Backup and restore

**Settings, Database, Backup services** offers External Memory, Local folder and WebDAV. Connect one, then the round + button creates a backup and tapping a backup file restores it. Automatic backups are in the [FAQ](FAQ.md).

- A backup can carry a password. Leave the field empty for none.
- If your WebDAV server asks for a client certificate, install the certificate on your phone first, then tap **Choose** beside **Client certificate** in the WebDAV form.
- The **Auto backup** settings can also write your transactions as a CSV file, which is not password protected.
- Before a restore replaces anything, the app saves a copy of your current data, with the same password as the file you restore, and the message at the end says where. That is usually Documents, Tallybook. The three newest copies are kept, and if the copy cannot be saved, nothing is restored.

## Import and export

**Settings, Database, Export data** writes CSV, XLS or PDF for the dates and wallets you choose. **Settings, Database, Import data** reads CSV only.

- An import opens **Review import** before anything is saved. It counts the rows to import, the rows that cannot be read and the rows already in the wallet. **Show rows** lists them, and you can untick any you do not want. **Save** in the toolbar imports the rest.
- A PDF can have a **Summary**, a **Categories** page and the **Transactions** themselves, each with its own box. **Landscape pages** is ticked at first, which leaves more room for the columns.
- **Optional columns** can add **Balance**, the wallet's balance after each row, to any of the three formats.
- A CSV export leaves out both sides of every transfer, because nothing in the file could pair them again. A transfer fee is still written, and XLS and PDF include transfers in full.

## The lock

**Settings, Utilities, Access protection** offers Pin code, Sequence, and Fingerprint on phones that support it.

- The lock asks again whenever you come back after more than a second away.
- While it is on, the notification for an added recurrence leaves out the description.
- While it is on, a screenshot of the app, and its preview in your recent apps, come out black.

## The widget

Add **Wallet balance** from your home screen's widgets and choose a wallet. It shows the balance and a button that adds a transaction to that wallet.

- With the lock on, it shows **Tallybook is locked** unless you ticked **Show the balance even when the app is locked**.

## Settings and utilities

**Settings** has User interface, Utilities, Database and About. The navigation drawer also holds **Calculator** and **Converter**.

- **Settings, User interface, Theme** offers Light, Dark, Deep dark and Follow system, which switches between Light and Dark with your phone's dark mode.
- On phones that support it, **Use system colors** takes the app's colors from your wallpaper, and **Color primary** and **Color accent** are hidden while it is on. **Income color** and **Expense color** set the colors for money coming in and going out.
- **Settings, User interface, Icons** lists everything that has an icon, with the missing icons first, and replacing a missing icon changes every item that uses it.
- **Settings, User interface, Open the calculator first** starts each new transaction on the calculator, and **Default wallet** picks the wallet it starts in.
- **Settings, User interface, Calendar** offers Gregorian Calendar and Persian Calendar, also called Jalali or Solar Hijri. Dates, month and year headers, the calendar screen, the date picker, and new monthly or yearly recurrences and budgets follow it. So does a PDF export, while CSV and XLS exports keep Gregorian dates.
- The recurrences and repeating budgets you already have stay on the calendar they were made with. To move one, edit it, tap **Recurrence**, press OK and save. After moving a recurrence, check the next date on its card, because one month can be added twice or skipped. A running budget moved this way first gets one short period with the whole limit.
- Tallybook 1.23.0 and older cannot restore a backup that holds a recurrence or a repeating budget on the Persian calendar.
- The Converter shows **Unknown** until it has a rate. **Settings, Utilities, Update exchange rates** downloads them. **Update every day** does it once a day while your wallets and main currency use more than one currency.
