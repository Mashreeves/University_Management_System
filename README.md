# ResultsHub - Student Results Management System

COMP 305 (Object Oriented Programming II, Java) group assignment, Kisii University.
A Java Swing desktop app backed by the MySQL 8 database `university_db`.

## What it does
- **Students:** view coursework, exam, total and grade; exam timetable and seat; send a complaint
- **Staff:** enter/edit marks for the units they teach, faculty timetable, answer complaints
- **HoD:** department timetable, room allocation, department students and results
- **Admin:** register students, register course units, allocate seats, assign lecturers

## How it is built (four layers)

```
gui (Swing)  ->  service (rules)  ->  dao (SQL)  ->  MySQL
```

Windows never contain SQL and never open a database connection directly.

```
src/
  entity/       data classes
  dao/          PreparedStatement SQL (StudentDAO, CourseDAO, EnrollmentDAO, ResultDAO, UserDAO ...)
  service/      business rules and password hashing
  gui/          Swing windows and panels (database work runs through Async/SwingWorker)
  util/db/      DBConnection (the ONE connection class)
  Main.java     start the app here
  ConnectionTest.java
docs/           team guide (PDF)
university_db.sql
lib/            mysql-connector-j-8.4.0.jar, jbcrypt-0.4.jar
```

### The database in one paragraph

`university_db` has **15 tables, 11 views, 9 triggers and 2 procedures**.

- The application writes only `coursework_mark` and `exam_mark`; `total_mark`
  (30% coursework + 70% exam) and `grade` are **generated columns** in MySQL.
- Triggers enforce the real rules: a mark can only be entered by the lecturer
  assigned to that unit in that term, a room cannot be double-booked, a seat must
  fit the room and belong to a student registered for the unit.
- Before changing marks the application runs
  `SET @current_user_id = <logged-in user_id>` on its connection, so `audit_log`
  records who changed every mark.
- Results screens read the views `v_student_transcript`, `v_student_gpa`,
  `v_results_summary`, `v_hod_results`, `v_exam_timetable`, `v_student_exam_seat`,
  `v_complaint_overview` and `v_user_directory`.

## Run it (IntelliJ IDEA, plain project - no Maven/Gradle)

1. Install and start MySQL 8.x.
2. Open MySQL Workbench and, **as root**, run `university_db.sql`. It creates the
   database, tables, views, triggers, procedures and demo rows. It is safe to run
   again.
3. Still as root, create the least-privilege application user (replace the
   password). Run all five statements:

```sql
CREATE USER IF NOT EXISTS 'uni_app'@'localhost' IDENTIFIED BY 'YOUR_STRONG_PASSWORD';
CREATE USER IF NOT EXISTS 'uni_app'@'127.0.0.1' IDENTIFIED BY 'YOUR_STRONG_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON university_db.* TO 'uni_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON university_db.* TO 'uni_app'@'127.0.0.1';
FLUSH PRIVILEGES;
```

   The app never connects as root. `EXECUTE` is needed for the two stored
   procedures; do not grant `ALL` or `GRANT OPTION`.
4. Copy `db.properties.example` to `db.properties` (beside `src`) and put the same
   username and password in it. `db.properties` is ignored by git and must never
   be committed.
5. The libraries are already configured in `ResultsHub.iml` and `.idea/libraries`:
   `lib/mysql-connector-j-8.4.0.jar` and `lib/jbcrypt-0.4.jar`.
   If the IDE does not see them: File > Project Structure > Libraries > `+` > Java >
   select both JARs from `lib/`.
6. Run `ConnectionTest.main()`. It must end with:

```
Configuration: uni_app@jdbc:mysql://localhost:3306/university_db?...
1. Connected to MySQL.
2. SELECT 1 returned 1.
3. Database name: university_db
4. Table count: 15
5. Saving temporary student TST... 
   Read back: TST... (found in students table)
   Temporary student deleted.
6. Login OK: admin role=Admin
7. Students read: 6 (first: BBM/0101/23)
8. Results read for INP15/0020/22: 3 (first: COMP301 grade=B)

ConnectionTest PASSED.
```

   Exit code `0` means every step worked; `1` means something above failed and
   the message says which step.

7. Build the project and run `Main`.

### If step 6 says `Access denied for user 'uni_app'`

The application user does not exist yet or the password in `db.properties` does
not match. Re-run the five statements in step 3 and copy the exact same password
into `db.properties`.

## MySQL Workbench

Create a connection with Hostname `127.0.0.1`, Port `3306`, username `uni_app`
and the password from `db.properties`. Set **Default Schema** to `university_db`.
Both the app and Workbench then use the same server, database and user, so a
student saved in the app appears in Workbench after refreshing the table.

## Test logins

Every seeded account uses the password **`ChangeMe@123`** (BCrypt hash in
`university_db.sql`) and is flagged `must_change_password`, so the app asks for a
new password at first login.

| Role | Username | Linked record |
|---|---|---|
| Admin | `admin` | - |
| HoD (Computer Science) | `hod.cs` | staff 1, Dr. Jane Wanjiru |
| Lecturer | `lecturer` | staff 2, Mr. Peter Otieno |
| Student | `INP15/0020/22` | Brian Mwangi |
| Student | `INP15/0021/22` | Faith Achieng |

Passwords are BCrypt. The verifier still accepts the old PBKDF2/SHA-256 hashes
and upgrades them to BCrypt after the next successful login. Only active
accounts can log in, and `users.last_login` is updated on every success.
`must_change_password` stays set until the user actually changes the password.

## Academic term

The original screens have no term selector. `util.AcademicTerm` uses `2026/2027`
semester `1`; override it with `-Dapp.academicYear=2025/2026 -Dapp.semester=2`.
The same values can come from the environment as `APP_ACADEMIC_YEAR` and
`APP_SEMESTER`.

## Connection settings

`util.db.DBConnection` reads `db.url`, `db.username` and `db.password` from
`db.properties` and nothing is hard-coded. Precedence for each key is:

1. system property (`-Ddb.username=...`) - always wins;
2. `db.properties` in the project root - the normal application config;
3. environment variable (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) - only used
   when the file does not define that key.

The file wins over environment variables on purpose: an old shell or IDE
variable such as `DB_USERNAME` must never silently hijack the app. Every
operation gets a fresh `Connection` that it closes itself.

If startup reports the wrong user, open a terminal and check for stale
overrides:

```powershell
Get-ChildItem Env:DB_*
```

Remove them with `Remove-Item Env:DB_USERNAME` (current window) or
`[Environment]::SetEnvironmentVariable('DB_USERNAME',$null,'User')` (Windows
user setting), then restart the IDE. `ConnectionTest` prints the resolved
`db.properties` path and username on its first line.

See `docs/ResultsHub_Project_Guide.pdf` for the full explanation.
