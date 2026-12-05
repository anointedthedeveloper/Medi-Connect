# MediConnect

A JavaFX + MySQL desktop application for **Philadelphia Medical Center (PMC)**. It is the case study in the Aptech *Developing JavaFX Applications* Project Guide.

Staff sign in, then manage doctors, patients, patient visits and bills, and run reports. All of the data is stored in MySQL through JDBC.

## Features (mapped to the guide's requirements)

| # | Requirement | Where |
|---|---|---|
| 1 | Verification and validation of a staff member | `LoginView`: staff ID format check, hashed password check, 30-second lock after 3 wrong tries. `PasswordView`: change password. `StaffView`: staff accounts |
| 2 | A GUI menu with the options | `Dashboard`: sidebar menu |
| 3 | Add, view, update, delete doctors and patients | `DoctorView`, `PatientView` (built on `RecordView`) |
| 4 | Enter patient visits, diagnosis and treatment | `VisitView`: visit numbers are set automatically so follow-ups can be tracked |
| 5 | Generate and print bills | `BillingView`: balance = visit charges minus earlier bills; part payments; printable receipt |
| 6 | Queries (patients on a date, number of doctors, ...) | `ReportsView`: 7 ready-made reports |
| 7 | Exit | Sidebar **Exit** (asks to confirm) |

The guide's sample acceptance criteria are covered too: an administrator account (`S001`) is created on first start, the administrator can create more staff accounts on the **Staff** page, and patients can be added, deleted, modified, listed and searched.

Also included:
- **Login slideshow:** the sign-in screen shows four slides about the app with photos from `src/application/slides` (1.jpg to 4.jpg). They cross-fade every 6 seconds and pause under the mouse. A slide with no photo shows a small preview card instead. The photos are free stock photos from [Unsplash](https://unsplash.com/license).
- **Sign-in extras:** *Remember my staff ID* (only the ID is kept on this computer, never the password), a Caps Lock warning, and *Forgot password?* help.
- **Roles:** every staff account has a role. Administrator: everything. Doctor: patients, visits, reports. Nurse: patients, visits. Receptionist: doctors, patients, visits, billing. Accountant: billing, reports. The sidebar only shows what the role can open.
- **Settings:** one card with its own menu of pages, each a list of rows: *Profile* (who you are and what you can open), *Password* (change it, with a strength bar and a live checklist of the rules), *Appearance* (light or dark, reduce motion), *Currency*, *Sign-in* (remember my staff ID) and *About*.
- **Currency:** the guide asks for fees and bills but names no currency, so an administrator picks the symbol in Settings > Currency (US dollar by default; naira, euro, pound, rupee, cedi, shilling, rand). Only the symbol changes; amounts are not converted.
- **Filters:** every list has drop-down filters next to the search box: doctors by specialization, patients by gender, age group and blood group, visits by date, doctor and first visit or follow-up, bills by date, payment and amount, staff by role.
- **Dark mode:** from Settings or the sun/moon button in the title bar. Every colour is a variable in `style.css`, so both themes stay readable. Printed receipts stay black on white.
- **Title bar:** a custom navy title bar (JavaFX 27 `HeaderBar`) with a menu button, the app name, the open page and who is signed in, plus the normal Windows buttons. The app opens maximised.
- **Folding sidebar:** the menu button folds the sidebar to icons (with tooltips) and opens it again.
- **Staff accounts (administrator only):** create sign-ins for new staff with a role, change a role, reset a password, delete an account. S001 and your own account are protected.
- **Card layout with icons:** sidebar icons, a home page with figures and a busiest-departments chart, list and form cards, a segmented payment picker and a printable receipt with a green header.
- **Loading spinner:** all database work runs on a background thread, so the window never freezes. When a page first opens it shows grey skeleton shapes (the outline of its table, figures and bars) that pulse until the data arrives. Saving and deleting show a spinner if they take a moment.
- **Animations:** pages fade and rise in, the Home cards come in one by one, figures count up and department bars fill, the sidebar slides in after sign-in, messages pop in, wrong input shakes, and switching light/dark cross-fades. Fields react as you type: the focused box glows teal and its label and icon turn teal, the icon taps with each key, the password strength bar and rule ticks spring in, and the Caps Lock warning pops up. *Settings → Appearance → Reduce motion* turns all of it off.
- **Responsive layout:** forms move under the lists on narrow windows, home tiles reflow, the sidebar slims down, and the login slideshow hides on small screens.
- **Teal-blue and white theme** (trust, calm, clinical reliability; a teal-to-cyan gradient in the title bar and login): flat surfaces, thin borders, one accent colour for actions, little motion. A placeholder app icon (a white cross on teal) is drawn in code until the real logo is ready.
- A search box on every list, column sorting (numbers sort as numbers), and tables that size columns to their content.
- Clear error messages for every input, and protection against deleting a doctor or patient that visits or bills still use.

## Design

- [docs/MediConnect-UI-UX.pdf](docs/MediConnect-UI-UX.pdf): the UI/UX document: principles, colours, type, rough wireframes with review notes, the target designs (including the loader, empty, message and confirm states), screenshots of the built app, small windows, motion and skeleton loading (rules, timings and frames captured mid-animation) and user flows.
- [Figma file](https://www.figma.com/design/6jbTTUgFcWmA4QtAwih7sG): colour variables (light and dark), text styles and building blocks; hand-drawn wireframes with review notes; editable designs of the main screens and states (the target, not a copy of the app); a Motion and loading row (a skeleton version of Patients, a Field component with Idle, Focused, Typing and Error states, a skeleton bar component and a timing spec); and screenshots of the built app, including frames of every animation.

## Tech

- Java 25+ and JavaFX 27 (JavaFX SDK at `C:\Users\anoin\JavaFX\javafx-sdk-27.0.1.1`)
- MySQL (XAMPP / MariaDB 10.4) on `127.0.0.1:3306`, user `root`, no password
- JDBC driver `lib/mysql-connector-j-26.10.0.jar` (included)
- Eclipse IDE

## Run it

1. **Start MySQL**: open the XAMPP Control Panel and click **Start** next to MySQL.
2. **Eclipse**: *File → Import → General → Existing Projects into Workspace*, then pick this folder.
   - The project expects an Eclipse user library named **JavaFX** (the same one as the HelloFx project).
   - Right-click **`MediConnect.launch` → Run As → MediConnect**. It already holds the JavaFX VM arguments.
   - If the JavaFX SDK is somewhere else, change the path in *Run Configurations → Arguments → VM arguments*.
3. **Without Eclipse**: double-click `run.bat`.

On the first start the app creates the `mediconnect` database and its tables (`src/application/schema.sql`), then loads sample data (`sample.sql`). Nothing needs to be set up by hand.

**Login:** staff ID `S001`, password `admin123`. There is also a sample receptionist: `S002` / `welcome1`. Change the password after signing in (sidebar → *Settings* → *Password*).

If your MySQL uses a different user or password, copy `db.properties.example` to `db.properties` and edit it. That file is ignored by git.

### Hosting the database online

The app works with any MySQL 8 or MariaDB server, not only XAMPP. So several computers can share one set of records.

1. **Create a MySQL database with a host.** Aiven, Railway and Clever Cloud have free tiers, and a school or office server works too. Write down the **host, port, user, password and database name** it gives you.
2. **Copy `db.properties.example` to `db.properties`** and fill it in, for example:
   ```properties
   url=jdbc:mysql://your-host.example.com:3306/
   user=your_user
   password=your_password
   database=your_database
   params=sslMode=REQUIRED
   ```
   Most hosts need SSL, so keep `params=sslMode=REQUIRED`. Leave `params` empty for XAMPP.
3. **Start the app.** On the first connection it creates the tables and the sample records in that database. You don't need to import anything. If you'd rather set it up yourself, run `schema.sql` and then `sample.sql` against the database, for example in phpMyAdmin or the host's SQL console.
4. **Give `db.properties` to each computer that should use the same records.** Don't commit it. It holds the password.

Settings → About shows which database the app is connected to.

## Database

These are the 5 tables from the guide: **Staff, Doctor, Patient, PatientDetails, Bill**. There are 5 small changes, each for a reason:

| Change | Why |
|---|---|
| `Staff.Password` is `VARCHAR(64)`, not `VARCHAR(10)` | It stores a SHA-256 hash, never the real password |
| `Doctor.PhoneNo` is `VARCHAR(15)`, not `int` | Phone numbers overflow `int` and can start with `+` or `0` |
| `PatientDetails.VisitDate` was added | Requirement 6 asks for patients visiting on a given date. The guide's table has no date |
| Foreign keys on `PatientDetails` and `Bill` | A doctor or patient that is still in use can't be deleted by mistake |
| `Staff.Role` was added | Each role sees only the pages it needs. Older databases get the column automatically |

IDs follow the guide's `VARCHAR(4)` size and are generated automatically: `D001` doctors, `P001` patients, `V001` visits, `S001` staff. `BillID` is an `AUTO_INCREMENT` number.

## Code structure (`src/application`)

| Class | What it does |
|---|---|
| `Main` | Entry point (`extends Application`). Shows the login, sets up the database in the background, owns the loading spinner, starts maximised |
| `Motion` | The animations (enter, count up, fill, shake, pop, theme cross-fade) and the skeleton loading shapes |
| `DB` | Every database call: connection, `query`, `update`, `insert`, `nextId`, password `hash`. Only `PreparedStatement` is used, so there is no SQL injection |
| `UI` | Shared helpers: background work (`async`), icons, cards, page headers, tables, message boxes, money format, the app icon |
| `LoginView` | Staff sign-in screen with the slideshow |
| `Dashboard` | Sidebar menu, home page with today's figures, change password, log out, exit |
| `RecordView` | Reusable add / view / update / delete screen: list, form, validation, search |
| `DoctorView`, `PatientView`, `VisitView` | Extend `RecordView` and describe their fields. `VisitView` overrides `beforeSave` to number visits |
| `StaffView` | Staff accounts: create with a role, change role, reset password, delete (administrator only) |
| `SettingsView` | Settings with its own menu: Profile, Password, Appearance, Sign-in, About |
| `PasswordView` | The Password page inside Settings: strength bar and checklist |
| `FilterBar` | The filter drop-downs above each list, working together with the search box |
| `BillingView` | Balance, bill generation, receipt printing (`PrinterJob`) |
| `ReportsView` | Ready-made queries shown in a table |
| `schema.sql`, `sample.sql`, `style.css` | Tables, sample data, blue-and-teal styling |

## Architecture

The app uses a two-tier design, as in the guide: the JavaFX client talks straight to the MySQL server through JDBC.

```
JavaFX screens (LoginView, Dashboard, *View)  →  UI.async (background thread)  →  DB (JDBC, PreparedStatement)  →  MySQL: mediconnect
```
