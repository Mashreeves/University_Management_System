-- ============================================================================
--  ResultsHub / University Management System
--  MySQL 8.0 schema for the `university_db` database
-- ============================================================================
--
--  This is the schema the Java application in this folder expects.  It is safe
--  to run again: tables use IF NOT EXISTS, triggers and procedures are dropped
--  before they are re-created, and the seed rows use INSERT IGNORE.
--
--  HOW TO RUN
--  ----------
--  1. In MySQL Workbench, connect as an administrator (root).
--  2. Open this file and execute it.  It creates the database, tables, views,
--     triggers, procedures and demo rows.
--  3. Create the least-privilege application user (run once, as root):
--
--       CREATE USER IF NOT EXISTS 'uni_app'@'localhost'
--         IDENTIFIED BY 'PUT_A_STRONG_PASSWORD_HERE';
--       CREATE USER IF NOT EXISTS 'uni_app'@'127.0.0.1'
--         IDENTIFIED BY 'PUT_A_STRONG_PASSWORD_HERE';
--       GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE
--         ON university_db.* TO 'uni_app'@'localhost';
--       GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE
--         ON university_db.* TO 'uni_app'@'127.0.0.1';
--       FLUSH PRIVILEGES;
--
--  4. Put the same username/password in db.properties (never commit that file).
--
--  The application never connects as root.  Never grant ALL or GRANT OPTION.
--
--  DEMO LOGINS (all seeded accounts use the password ChangeMe@123 and are
--  flagged must_change_password = 1):
--    admin           Administrator
--    hod.cs          Head of Department (Computer Science)
--    lecturer        Lecturer (Mr. Peter Otieno)
--    INP15/0020/22   Student (Brian Mwangi)
--    INP15/0021/22   Student (Faith Achieng)
--
--  Total: 15 tables, 11 views, 9 triggers, 2 procedures.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS university_db
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE university_db;

SET NAMES utf8mb4;

-- ============================================================================
--  1. LOGIN ROLES AND ACADEMIC STRUCTURE
-- ============================================================================

CREATE TABLE IF NOT EXISTS roles (
  role_code    VARCHAR(20)  NOT NULL,
  description  VARCHAR(150) NULL,
  PRIMARY KEY (role_code)
) ENGINE=InnoDB COMMENT='Login roles: Admin, Student, Staff, HoD';

CREATE TABLE IF NOT EXISTS departments (
  department_id    INT          NOT NULL AUTO_INCREMENT,
  code             VARCHAR(10)  NOT NULL,
  department_name  VARCHAR(120) NOT NULL,
  hod_staff_id     INT          NULL,
  created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (department_id),
  UNIQUE KEY uq_departments_code (code),
  UNIQUE KEY uq_departments_name (department_name)
) ENGINE=InnoDB COMMENT='Academic departments; hod_staff_id points to the Head of Department';

CREATE TABLE IF NOT EXISTS programmes (
  programme_id    INT          NOT NULL AUTO_INCREMENT,
  programme_code  VARCHAR(15)  NOT NULL,
  programme_name  VARCHAR(150) NOT NULL,
  department_id   INT          NOT NULL,
  duration_years  TINYINT      NOT NULL DEFAULT 4,
  created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (programme_id),
  UNIQUE KEY uq_programmes_code (programme_code),
  KEY ix_programmes_department (department_id),
  CONSTRAINT fk_programmes_department FOREIGN KEY (department_id)
    REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_programmes_duration CHECK (duration_years BETWEEN 1 AND 8)
) ENGINE=InnoDB COMMENT='Degree programmes, each owned by one department';

-- ============================================================================
--  2. PEOPLE
-- ============================================================================

CREATE TABLE IF NOT EXISTS students (
  reg_no         VARCHAR(30)  NOT NULL,
  full_name      VARCHAR(120) NOT NULL,
  gender         ENUM('Male','Female','Other') NULL,
  date_of_birth  DATE         NULL,
  email          VARCHAR(120) NULL,
  phone          VARCHAR(20)  NULL,
  programme_id   INT          NOT NULL,
  year_of_study  TINYINT      NOT NULL DEFAULT 1,
  status         ENUM('Active','Deferred','Suspended','Graduated') NOT NULL DEFAULT 'Active',
  created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (reg_no),
  UNIQUE KEY uq_students_email (email),
  KEY ix_students_programme (programme_id),
  KEY ix_students_name (full_name),
  CONSTRAINT fk_students_programme FOREIGN KEY (programme_id)
    REFERENCES programmes (programme_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_students_year CHECK (year_of_study BETWEEN 1 AND 8)
) ENGINE=InnoDB COMMENT='Students; one programme per student';

CREATE TABLE IF NOT EXISTS staff (
  staff_id       INT          NOT NULL AUTO_INCREMENT,
  staff_no       VARCHAR(20)  NOT NULL,
  full_name      VARCHAR(120) NOT NULL,
  email          VARCHAR(120) NULL,
  phone          VARCHAR(20)  NULL,
  department_id  INT          NOT NULL,
  rank_title     VARCHAR(60)  NULL,
  created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (staff_id),
  UNIQUE KEY uq_staff_no (staff_no),
  UNIQUE KEY uq_staff_email (email),
  KEY ix_staff_department (department_id),
  CONSTRAINT fk_staff_department FOREIGN KEY (department_id)
    REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB COMMENT='Teaching staff; rank_title replaces the reserved word RANK';

-- departments.hod_staff_id and staff.department_id reference each other, so the
-- second foreign key is added only after both tables exist.  The procedure makes
-- this safe to re-run.
DROP PROCEDURE IF EXISTS sp_add_hod_fk;

DELIMITER $$

CREATE PROCEDURE sp_add_hod_fk()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints
                 WHERE constraint_schema = DATABASE()
                   AND table_name = 'departments'
                   AND constraint_name = 'fk_departments_hod') THEN
    ALTER TABLE departments
      ADD CONSTRAINT fk_departments_hod FOREIGN KEY (hod_staff_id)
      REFERENCES staff (staff_id) ON DELETE SET NULL ON UPDATE CASCADE;
  END IF;
END$$

DELIMITER ;

CALL sp_add_hod_fk();

DROP PROCEDURE sp_add_hod_fk;

-- ============================================================================
--  3. COURSE UNITS, TEACHING AND ENROLMENT
-- ============================================================================

CREATE TABLE IF NOT EXISTS course_units (
  unit_code      VARCHAR(15)  NOT NULL,
  unit_name      VARCHAR(150) NOT NULL,
  credit_hours   TINYINT      NOT NULL DEFAULT 3,
  department_id  INT          NOT NULL,
  programme_id   INT          NOT NULL,
  year_of_study  TINYINT      NOT NULL DEFAULT 1,
  semester       TINYINT      NOT NULL DEFAULT 1,
  created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (unit_code),
  KEY ix_units_department (department_id),
  KEY ix_units_programme (programme_id),
  CONSTRAINT fk_units_department FOREIGN KEY (department_id)
    REFERENCES departments (department_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_units_programme FOREIGN KEY (programme_id)
    REFERENCES programmes (programme_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_units_credits CHECK (credit_hours BETWEEN 1 AND 12),
  CONSTRAINT chk_units_semester CHECK (semester IN (1,2,3)),
  CONSTRAINT chk_units_year CHECK (year_of_study BETWEEN 1 AND 8)
) ENGINE=InnoDB COMMENT='Course units; each belongs to one department and one programme';

CREATE TABLE IF NOT EXISTS teaching_assignments (
  assignment_id  INT         NOT NULL AUTO_INCREMENT,
  staff_id       INT         NOT NULL,
  unit_code      VARCHAR(15) NOT NULL,
  academic_year  VARCHAR(9)  NOT NULL,
  semester       TINYINT     NOT NULL,
  created_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (assignment_id),
  UNIQUE KEY uq_teaching (staff_id, unit_code, academic_year, semester),
  KEY ix_teaching_unit_term (unit_code, academic_year, semester),
  CONSTRAINT fk_teaching_staff FOREIGN KEY (staff_id)
    REFERENCES staff (staff_id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_teaching_unit FOREIGN KEY (unit_code)
    REFERENCES course_units (unit_code) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT chk_teaching_year CHECK (academic_year REGEXP '^[0-9]{4}/[0-9]{4}$'),
  CONSTRAINT chk_teaching_semester CHECK (semester IN (1,2,3))
) ENGINE=InnoDB COMMENT='Lecturer-to-unit assignments for an academic year and semester';

CREATE TABLE IF NOT EXISTS enrollments (
  enrollment_id    INT         NOT NULL AUTO_INCREMENT,
  student_reg_no   VARCHAR(30) NOT NULL,
  unit_code        VARCHAR(15) NOT NULL,
  academic_year    VARCHAR(9)  NOT NULL,
  semester         TINYINT     NOT NULL,
  registered_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (enrollment_id),
  UNIQUE KEY uq_enrollment (student_reg_no, unit_code, academic_year, semester),
  KEY ix_enrollment_unit_term (unit_code, academic_year, semester),
  CONSTRAINT fk_enrollment_student FOREIGN KEY (student_reg_no)
    REFERENCES students (reg_no) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_enrollment_unit FOREIGN KEY (unit_code)
    REFERENCES course_units (unit_code) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT chk_enrollment_year CHECK (academic_year REGEXP '^[0-9]{4}/[0-9]{4}$'),
  CONSTRAINT chk_enrollment_semester CHECK (semester IN (1,2,3))
) ENGINE=InnoDB COMMENT='Unit registrations; a student cannot register for the same unit twice in a term';

CREATE TABLE IF NOT EXISTS users (
  user_id              INT          NOT NULL AUTO_INCREMENT,
  username             VARCHAR(50)  NOT NULL,
  password_hash        VARCHAR(255) NOT NULL,
  role_code            VARCHAR(20)  NOT NULL,
  student_reg_no       VARCHAR(30)  NULL,
  staff_id             INT          NULL,
  is_active            TINYINT(1)   NOT NULL DEFAULT 1,
  must_change_password TINYINT(1)   NOT NULL DEFAULT 1,
  last_login           TIMESTAMP    NULL,
  created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  UNIQUE KEY uq_users_username (username),
  KEY ix_users_role (role_code),
  KEY ix_users_student (student_reg_no),
  KEY ix_users_staff (staff_id),
  CONSTRAINT fk_users_role FOREIGN KEY (role_code)
    REFERENCES roles (role_code) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_users_student FOREIGN KEY (student_reg_no)
    REFERENCES students (reg_no) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_users_staff FOREIGN KEY (staff_id)
    REFERENCES staff (staff_id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB COMMENT='Accounts; student/staff links depend on the role';

-- ============================================================================
--  4. RESULTS, ROOMS AND COMPLAINTS
-- ============================================================================

CREATE TABLE IF NOT EXISTS results (
  result_id            INT          NOT NULL AUTO_INCREMENT,
  enrollment_id        INT          NOT NULL,
  coursework_mark      DECIMAL(5,2) NULL,
  exam_mark            DECIMAL(5,2) NULL,
  total_mark           DECIMAL(5,2) GENERATED ALWAYS AS
                         (ROUND(coursework_mark * 0.30 + exam_mark * 0.70, 2)) STORED,
  grade                CHAR(1)      GENERATED ALWAYS AS
                         (CASE WHEN total_mark IS NULL THEN NULL
                               WHEN total_mark >= 70 THEN 'A'
                               WHEN total_mark >= 60 THEN 'B'
                               WHEN total_mark >= 50 THEN 'C'
                               WHEN total_mark >= 40 THEN 'D'
                               ELSE 'E' END) STORED,
  entered_by_staff_id  INT          NULL,
  entered_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (result_id),
  UNIQUE KEY uq_results_enrollment (enrollment_id),
  KEY ix_results_staff (entered_by_staff_id),
  KEY ix_results_grade (grade),
  CONSTRAINT fk_results_enrollment FOREIGN KEY (enrollment_id)
    REFERENCES enrollments (enrollment_id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_results_staff FOREIGN KEY (entered_by_staff_id)
    REFERENCES staff (staff_id) ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT chk_results_coursework CHECK (coursework_mark IS NULL OR coursework_mark BETWEEN 0 AND 100),
  CONSTRAINT chk_results_exam CHECK (exam_mark IS NULL OR exam_mark BETWEEN 0 AND 100)
) ENGINE=InnoDB COMMENT='Marks; total_mark and grade are computed by the database';

CREATE TABLE IF NOT EXISTS rooms (
  room_id    INT          NOT NULL AUTO_INCREMENT,
  room_name  VARCHAR(50)  NOT NULL,
  building   VARCHAR(80)  NULL,
  capacity   SMALLINT     NOT NULL,
  PRIMARY KEY (room_id),
  UNIQUE KEY uq_rooms_name (room_name),
  CONSTRAINT chk_rooms_capacity CHECK (capacity > 0)
) ENGINE=InnoDB COMMENT='Lecture halls and labs used for exams';

CREATE TABLE IF NOT EXISTS room_allocations (
  allocation_id       INT         NOT NULL AUTO_INCREMENT,
  room_id             INT         NOT NULL,
  unit_code           VARCHAR(15) NOT NULL,
  exam_date           DATE        NOT NULL,
  start_time          TIME        NOT NULL,
  end_time            TIME        NOT NULL,
  examiner_staff_id   INT         NULL,
  PRIMARY KEY (allocation_id),
  UNIQUE KEY uq_room_slot (room_id, exam_date, start_time),
  KEY ix_alloc_unit (unit_code),
  KEY ix_alloc_examiner (examiner_staff_id),
  CONSTRAINT fk_alloc_room FOREIGN KEY (room_id)
    REFERENCES rooms (room_id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_alloc_unit FOREIGN KEY (unit_code)
    REFERENCES course_units (unit_code) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_alloc_examiner FOREIGN KEY (examiner_staff_id)
    REFERENCES staff (staff_id) ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT chk_alloc_times CHECK (end_time > start_time)
) ENGINE=InnoDB COMMENT='Exam timetable; overlapping bookings of one room are blocked by trigger';

CREATE TABLE IF NOT EXISTS seat_allocations (
  seat_allocation_id  INT         NOT NULL AUTO_INCREMENT,
  allocation_id       INT         NOT NULL,
  student_reg_no      VARCHAR(30) NOT NULL,
  seat_number         SMALLINT    NOT NULL,
  PRIMARY KEY (seat_allocation_id),
  UNIQUE KEY uq_seat_number (allocation_id, seat_number),
  UNIQUE KEY uq_seat_student (allocation_id, student_reg_no),
  KEY ix_seat_student (student_reg_no),
  CONSTRAINT fk_seat_alloc FOREIGN KEY (allocation_id)
    REFERENCES room_allocations (allocation_id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_seat_student FOREIGN KEY (student_reg_no)
    REFERENCES students (reg_no) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT chk_seat_number CHECK (seat_number > 0)
) ENGINE=InnoDB COMMENT='Seats derived from the exam timetable (replaces student.SeatNO)';

CREATE TABLE IF NOT EXISTS complaints (
  complaint_id            INT         NOT NULL AUTO_INCREMENT,
  student_reg_no          VARCHAR(30) NOT NULL,
  unit_code               VARCHAR(15) NOT NULL,
  message                 TEXT        NOT NULL,
  status                  ENUM('Pending','In Review','Resolved','Rejected') NOT NULL DEFAULT 'Pending',
  response                TEXT        NULL,
  responded_by_staff_id   INT         NULL,
  submitted_at            TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  responded_at            TIMESTAMP   NULL,
  PRIMARY KEY (complaint_id),
  KEY ix_complaints_student (student_reg_no),
  KEY ix_complaints_unit (unit_code),
  KEY ix_complaints_status (status),
  CONSTRAINT fk_complaints_student FOREIGN KEY (student_reg_no)
    REFERENCES students (reg_no) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_complaints_unit FOREIGN KEY (unit_code)
    REFERENCES course_units (unit_code) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_complaints_staff FOREIGN KEY (responded_by_staff_id)
    REFERENCES staff (staff_id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB COMMENT='Result complaints raised by students and answered by staff';

CREATE TABLE IF NOT EXISTS audit_log (
  audit_id            BIGINT       NOT NULL AUTO_INCREMENT,
  result_id           INT          NOT NULL,
  action              ENUM('INSERT','UPDATE','DELETE') NOT NULL,
  old_coursework      DECIMAL(5,2) NULL,
  old_exam            DECIMAL(5,2) NULL,
  old_total           DECIMAL(5,2) NULL,
  old_grade           CHAR(1)      NULL,
  new_coursework      DECIMAL(5,2) NULL,
  new_exam            DECIMAL(5,2) NULL,
  new_total           DECIMAL(5,2) NULL,
  new_grade           CHAR(1)      NULL,
  changed_by_user_id  INT          NULL,
  changed_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (audit_id),
  KEY ix_audit_result (result_id),
  KEY ix_audit_changed_at (changed_at)
) ENGINE=InnoDB COMMENT='Audit trail for results (filled by triggers)';

-- ============================================================================
--  5. TRIGGERS
--  The application sets @current_user_id on its connection before changing
--  results, so audit rows record who made the change.
-- ============================================================================

DROP TRIGGER IF EXISTS trg_results_ai_audit;
DROP TRIGGER IF EXISTS trg_results_au_audit;
DROP TRIGGER IF EXISTS trg_results_ad_audit;
DROP TRIGGER IF EXISTS trg_results_bi_lecturer;
DROP TRIGGER IF EXISTS trg_results_bu_lecturer;
DROP TRIGGER IF EXISTS trg_alloc_bi_overlap;
DROP TRIGGER IF EXISTS trg_alloc_bu_overlap;
DROP TRIGGER IF EXISTS trg_seat_bi_check;
DROP TRIGGER IF EXISTS trg_users_bi_link;

DELIMITER $$

-- 1-3: audit trail for results
CREATE TRIGGER trg_results_ai_audit AFTER INSERT ON results FOR EACH ROW
BEGIN
  INSERT INTO audit_log (result_id, action, new_coursework, new_exam, new_total, new_grade, changed_by_user_id)
  VALUES (NEW.result_id, 'INSERT', NEW.coursework_mark, NEW.exam_mark, NEW.total_mark, NEW.grade, @current_user_id);
END$$

CREATE TRIGGER trg_results_au_audit AFTER UPDATE ON results FOR EACH ROW
BEGIN
  INSERT INTO audit_log (result_id, action,
                         old_coursework, old_exam, old_total, old_grade,
                         new_coursework, new_exam, new_total, new_grade, changed_by_user_id)
  VALUES (NEW.result_id, 'UPDATE',
          OLD.coursework_mark, OLD.exam_mark, OLD.total_mark, OLD.grade,
          NEW.coursework_mark, NEW.exam_mark, NEW.total_mark, NEW.grade, @current_user_id);
END$$

CREATE TRIGGER trg_results_ad_audit AFTER DELETE ON results FOR EACH ROW
BEGIN
  INSERT INTO audit_log (result_id, action, old_coursework, old_exam, old_total, old_grade, changed_by_user_id)
  VALUES (OLD.result_id, 'DELETE', OLD.coursework_mark, OLD.exam_mark, OLD.total_mark, OLD.grade, @current_user_id);
END$$

-- 4-5: only the lecturer assigned to the unit in that term may enter marks
CREATE TRIGGER trg_results_bi_lecturer BEFORE INSERT ON results FOR EACH ROW
BEGIN
  DECLARE v_ok INT DEFAULT 1;
  IF NEW.entered_by_staff_id IS NOT NULL THEN
    SELECT COUNT(*) INTO v_ok
      FROM enrollments e
      JOIN teaching_assignments t
        ON t.unit_code = e.unit_code AND t.academic_year = e.academic_year AND t.semester = e.semester
     WHERE e.enrollment_id = NEW.enrollment_id AND t.staff_id = NEW.entered_by_staff_id;
    IF v_ok = 0 THEN
      SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'The lecturer is not assigned to this unit in this academic term';
    END IF;
  END IF;
END$$

CREATE TRIGGER trg_results_bu_lecturer BEFORE UPDATE ON results FOR EACH ROW
BEGIN
  DECLARE v_ok INT DEFAULT 1;
  IF NEW.entered_by_staff_id IS NOT NULL THEN
    SELECT COUNT(*) INTO v_ok
      FROM enrollments e
      JOIN teaching_assignments t
        ON t.unit_code = e.unit_code AND t.academic_year = e.academic_year AND t.semester = e.semester
     WHERE e.enrollment_id = NEW.enrollment_id AND t.staff_id = NEW.entered_by_staff_id;
    IF v_ok = 0 THEN
      SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'The lecturer is not assigned to this unit in this academic term';
    END IF;
  END IF;
END$$

-- 6-7: one room cannot be double-booked for overlapping times
CREATE TRIGGER trg_alloc_bi_overlap BEFORE INSERT ON room_allocations FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM room_allocations
              WHERE room_id = NEW.room_id AND exam_date = NEW.exam_date
                AND NEW.start_time < end_time AND NEW.end_time > start_time) THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'That room is already booked for an overlapping time';
  END IF;
END$$

CREATE TRIGGER trg_alloc_bu_overlap BEFORE UPDATE ON room_allocations FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM room_allocations
              WHERE room_id = NEW.room_id AND exam_date = NEW.exam_date
                AND allocation_id <> NEW.allocation_id
                AND NEW.start_time < end_time AND NEW.end_time > start_time) THEN
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'That room is already booked for an overlapping time';
  END IF;
END$$

-- 8: a seat must be inside the room and the student must be registered for the unit
CREATE TRIGGER trg_seat_bi_check BEFORE INSERT ON seat_allocations FOR EACH ROW
BEGIN
  DECLARE v_capacity INT;
  DECLARE v_unit VARCHAR(15);
  DECLARE v_registered INT;
  SELECT r.capacity, ra.unit_code INTO v_capacity, v_unit
    FROM room_allocations ra JOIN rooms r ON r.room_id = ra.room_id
   WHERE ra.allocation_id = NEW.allocation_id;
  IF NEW.seat_number > v_capacity THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Seat number exceeds the room capacity';
  END IF;
  SELECT COUNT(*) INTO v_registered FROM enrollments
   WHERE student_reg_no = NEW.student_reg_no AND unit_code = v_unit;
  IF v_registered = 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Student is not registered for this unit';
  END IF;
END$$

-- 9: role must match the student/staff link
CREATE TRIGGER trg_users_bi_link BEFORE INSERT ON users FOR EACH ROW
BEGIN
  IF NEW.role_code = 'Student' AND NEW.student_reg_no IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Student accounts must be linked to a student record';
  END IF;
  IF NEW.role_code IN ('Staff','HoD') AND NEW.staff_id IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Staff and HoD accounts must be linked to a staff record';
  END IF;
END$$

DELIMITER ;

-- ============================================================================
--  6. VIEWS
-- ============================================================================

CREATE OR REPLACE VIEW v_department_students AS
SELECT d.department_name, s.reg_no, s.full_name, p.programme_name, s.year_of_study, s.status
  FROM students s
  JOIN programmes p ON p.programme_id = s.programme_id
  JOIN departments d ON d.department_id = p.department_id;

CREATE OR REPLACE VIEW v_course_enrollment_list AS
SELECT e.unit_code, cu.unit_name, e.academic_year, e.semester, s.reg_no, s.full_name
  FROM enrollments e
  JOIN students s ON s.reg_no = e.student_reg_no
  JOIN course_units cu ON cu.unit_code = e.unit_code;

CREATE OR REPLACE VIEW v_lecturer_workload AS
SELECT cu.unit_code, cu.unit_name, d.department_name, st.full_name,
       t.academic_year, t.semester,
       (SELECT COUNT(*) FROM enrollments e
         WHERE e.unit_code = t.unit_code AND e.academic_year = t.academic_year
           AND e.semester = t.semester) AS enrolled_students
  FROM teaching_assignments t
  JOIN staff st ON st.staff_id = t.staff_id
  JOIN course_units cu ON cu.unit_code = t.unit_code
  JOIN departments d ON d.department_id = cu.department_id;

CREATE OR REPLACE VIEW v_student_transcript AS
SELECT s.reg_no, s.full_name, e.unit_code, cu.unit_name, cu.credit_hours,
       e.academic_year, e.semester,
       r.coursework_mark, r.exam_mark, r.total_mark, r.grade
  FROM enrollments e
  JOIN students s ON s.reg_no = e.student_reg_no
  JOIN course_units cu ON cu.unit_code = e.unit_code
  LEFT JOIN results r ON r.enrollment_id = e.enrollment_id;

CREATE OR REPLACE VIEW v_student_gpa AS
SELECT s.reg_no, s.full_name,
       COALESCE(SUM(cu.credit_hours), 0) AS registered_credits,
       COALESCE(SUM(CASE WHEN r.grade IS NOT NULL THEN cu.credit_hours END), 0) AS graded_credits,
       ROUND(SUM(CASE r.grade WHEN 'A' THEN 4 WHEN 'B' THEN 3 WHEN 'C' THEN 2
                              WHEN 'D' THEN 1 WHEN 'E' THEN 0 END * cu.credit_hours)
             / NULLIF(SUM(CASE WHEN r.grade IS NOT NULL THEN cu.credit_hours END), 0), 2) AS gpa
  FROM students s
  LEFT JOIN enrollments e ON e.student_reg_no = s.reg_no
  LEFT JOIN course_units cu ON cu.unit_code = e.unit_code
  LEFT JOIN results r ON r.enrollment_id = e.enrollment_id
 GROUP BY s.reg_no, s.full_name;

CREATE OR REPLACE VIEW v_results_summary AS
SELECT cu.unit_code, cu.unit_name,
       COUNT(e.enrollment_id) AS enrolled,
       COUNT(r.total_mark) AS graded,
       ROUND(AVG(r.total_mark), 2) AS average_total,
       ROUND(100 * SUM(r.total_mark >= 40) / NULLIF(COUNT(r.total_mark), 0), 2) AS pass_rate_pct
  FROM course_units cu
  LEFT JOIN enrollments e ON e.unit_code = cu.unit_code
  LEFT JOIN results r ON r.enrollment_id = e.enrollment_id
 GROUP BY cu.unit_code, cu.unit_name;

CREATE OR REPLACE VIEW v_hod_results AS
SELECT d.department_name, s.reg_no, s.full_name, e.unit_code, e.academic_year, e.semester,
       r.coursework_mark, r.exam_mark, r.total_mark, r.grade
  FROM enrollments e
  JOIN students s ON s.reg_no = e.student_reg_no
  JOIN course_units cu ON cu.unit_code = e.unit_code
  JOIN departments d ON d.department_id = cu.department_id
  LEFT JOIN results r ON r.enrollment_id = e.enrollment_id;

CREATE OR REPLACE VIEW v_exam_timetable AS
SELECT ra.allocation_id, ra.unit_code, cu.unit_name, rm.room_name,
       ra.exam_date, ra.start_time, ra.end_time, st.full_name AS examiner
  FROM room_allocations ra
  JOIN course_units cu ON cu.unit_code = ra.unit_code
  JOIN rooms rm ON rm.room_id = ra.room_id
  LEFT JOIN staff st ON st.staff_id = ra.examiner_staff_id;

CREATE OR REPLACE VIEW v_student_exam_seat AS
SELECT sa.student_reg_no, ra.unit_code, ra.exam_date, ra.start_time, rm.room_name, sa.seat_number
  FROM seat_allocations sa
  JOIN room_allocations ra ON ra.allocation_id = sa.allocation_id
  JOIN rooms rm ON rm.room_id = ra.room_id;

CREATE OR REPLACE VIEW v_complaint_overview AS
SELECT c.complaint_id, c.student_reg_no, s.full_name AS student_name, c.unit_code,
       c.status, c.submitted_at, c.response, st.full_name AS responded_by
  FROM complaints c
  JOIN students s ON s.reg_no = c.student_reg_no
  LEFT JOIN staff st ON st.staff_id = c.responded_by_staff_id;

CREATE OR REPLACE VIEW v_user_directory AS
SELECT u.user_id, u.username, u.role_code,
       COALESCE(s.full_name, st.full_name, u.username) AS display_name,
       u.is_active, u.must_change_password, u.last_login
  FROM users u
  LEFT JOIN students s ON s.reg_no = u.student_reg_no
  LEFT JOIN staff st ON st.staff_id = u.staff_id;

-- ============================================================================
--  7. PROCEDURES
-- ============================================================================

DROP PROCEDURE IF EXISTS sp_student_gpa;
DROP PROCEDURE IF EXISTS sp_register_unit;

DELIMITER $$

CREATE PROCEDURE sp_student_gpa(IN p_reg_no VARCHAR(30))
BEGIN
  SELECT reg_no, full_name, registered_credits, graded_credits, gpa
    FROM v_student_gpa WHERE reg_no = p_reg_no;
END$$

CREATE PROCEDURE sp_register_unit(IN p_reg_no VARCHAR(30), IN p_unit_code VARCHAR(15),
                                  IN p_year VARCHAR(9), IN p_semester TINYINT)
BEGIN
  DECLARE EXIT HANDLER FOR 1062
    SIGNAL SQLSTATE '45000'
      SET MESSAGE_TEXT = 'Student is already registered for this unit in this term';
  IF NOT EXISTS (SELECT 1 FROM students WHERE reg_no = p_reg_no) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Student does not exist';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM course_units WHERE unit_code = p_unit_code) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Course unit does not exist';
  END IF;
  INSERT INTO enrollments (student_reg_no, unit_code, academic_year, semester)
  VALUES (p_reg_no, p_unit_code, p_year, p_semester);
END$$

DELIMITER ;

-- ============================================================================
--  8. SEED DATA  (safe to re-run)
--  Current term: 2026/2027, semester 1.  Password for all users: ChangeMe@123
--  Password hash: BCrypt (cost 10) as required by service.PasswordUtil.
-- ============================================================================

INSERT IGNORE INTO roles (role_code, description) VALUES
 ('Admin',   'System administrator'),
 ('Student', 'Student: views own results, registers units, raises complaints'),
 ('Staff',   'Lecturer: enters marks for assigned units'),
 ('HoD',     'Head of Department: department-wide results and assignments');

INSERT IGNORE INTO departments (department_id, code, department_name) VALUES
 (1, 'CS',  'Computer Science'),
 (2, 'BA',  'Business Administration'),
 (3, 'EE',  'Electrical Engineering');

INSERT IGNORE INTO programmes (programme_id, programme_code, programme_name, department_id, duration_years) VALUES
 (1, 'BSC-CS', 'BSc Computer Science',            1, 4),
 (2, 'BSC-IT', 'BSc Information Technology',      1, 4),
 (3, 'BBM',    'Bachelor of Business Management', 2, 4),
 (4, 'BSC-EE', 'BSc Electrical Engineering',      3, 5);

INSERT IGNORE INTO staff (staff_id, staff_no, full_name, email, department_id, rank_title) VALUES
 (1, 'STF001', 'Dr. Jane Wanjiru',     'jane.wanjiru@university.test',    1, 'Senior Lecturer'),
 (2, 'STF002', 'Mr. Peter Otieno',     'peter.otieno@university.test',    1, 'Lecturer'),
 (3, 'STF003', 'Dr. Grace Njeri',      'grace.njeri@university.test',     2, 'Senior Lecturer'),
 (4, 'STF004', 'Prof. Samuel Kiprono', 'samuel.kiprono@university.test',  3, 'Professor');

UPDATE departments SET hod_staff_id = 1 WHERE department_id = 1 AND hod_staff_id IS NULL;
UPDATE departments SET hod_staff_id = 3 WHERE department_id = 2 AND hod_staff_id IS NULL;
UPDATE departments SET hod_staff_id = 4 WHERE department_id = 3 AND hod_staff_id IS NULL;

INSERT IGNORE INTO course_units (unit_code, unit_name, credit_hours, department_id, programme_id, year_of_study, semester) VALUES
 ('COMP101', 'Introduction to Programming',    3, 1, 1, 1, 1),
 ('COMP301', 'Database Systems',               3, 1, 1, 3, 1),
 ('COMP302', 'Software Engineering',           3, 1, 1, 3, 1),
 ('COMP305', 'Object-Oriented Programming II', 3, 1, 1, 3, 1),
 ('BBM201',  'Principles of Management',       3, 2, 3, 2, 1);

INSERT IGNORE INTO students (reg_no, full_name, gender, email, programme_id, year_of_study) VALUES
 ('INP15/0020/22', 'Brian Mwangi',  'Male',   'brian.mwangi@student.test',  1, 3),
 ('INP15/0021/22', 'Faith Achieng', 'Female', 'faith.achieng@student.test', 1, 3),
 ('INP15/0035/22', 'Kevin Kamau',   'Male',   'kevin.kamau@student.test',   2, 3),
 ('BBM/0101/23',   'Mercy Chebet',  'Female', 'mercy.chebet@student.test',  3, 2),
 ('BBM/0102/23',   'Daniel Omondi', 'Male',   'daniel.omondi@student.test', 3, 2),
 ('EEE/0007/22',   'Ann Wambui',    'Female', 'ann.wambui@student.test',    4, 3);

INSERT IGNORE INTO teaching_assignments (staff_id, unit_code, academic_year, semester) VALUES
 (1, 'COMP301', '2026/2027', 1),
 (2, 'COMP302', '2026/2027', 1),
 (2, 'COMP305', '2026/2027', 1),
 (1, 'COMP101', '2026/2027', 1),
 (3, 'BBM201',  '2026/2027', 1);

INSERT IGNORE INTO enrollments (student_reg_no, unit_code, academic_year, semester) VALUES
 ('INP15/0020/22', 'COMP301', '2026/2027', 1),
 ('INP15/0020/22', 'COMP302', '2026/2027', 1),
 ('INP15/0020/22', 'COMP305', '2026/2027', 1),
 ('INP15/0021/22', 'COMP301', '2026/2027', 1),
 ('INP15/0021/22', 'COMP302', '2026/2027', 1),
 ('INP15/0035/22', 'COMP301', '2026/2027', 1),
 ('BBM/0101/23',   'BBM201',  '2026/2027', 1),
 ('BBM/0102/23',   'BBM201',  '2026/2027', 1);

INSERT IGNORE INTO results (enrollment_id, coursework_mark, exam_mark, entered_by_staff_id)
SELECT e.enrollment_id, v.cw, v.ex, v.staff_id
  FROM (SELECT 'INP15/0020/22' AS reg, 'COMP301' AS unit, 72 AS cw, 68 AS ex, 1 AS staff_id
        UNION ALL SELECT 'INP15/0020/22', 'COMP302', 65, 58, 2
        UNION ALL SELECT 'INP15/0020/22', 'COMP305', 80, 74, 2
        UNION ALL SELECT 'INP15/0021/22', 'COMP301', 55, 49, 1
        UNION ALL SELECT 'INP15/0021/22', 'COMP302', 40, 35, 2
        UNION ALL SELECT 'BBM/0101/23',   'BBM201',  70, 66, 3) v
  JOIN enrollments e
    ON e.student_reg_no = v.reg AND e.unit_code = v.unit
   AND e.academic_year = '2026/2027' AND e.semester = 1;

INSERT IGNORE INTO rooms (room_id, room_name, building, capacity) VALUES
 (1, 'LT1',  'Main Block',    120),
 (2, 'LAB2', 'Science Block',  40);

INSERT INTO room_allocations (room_id, unit_code, exam_date, start_time, end_time, examiner_staff_id)
SELECT v.room_id, v.unit_code, v.exam_date, v.start_time, v.end_time, v.examiner
  FROM (SELECT 1 AS room_id, 'COMP301' AS unit_code, DATE '2027-01-18' AS exam_date,
               TIME '09:00:00' AS start_time, TIME '12:00:00' AS end_time, 1 AS examiner
        UNION ALL SELECT 1, 'COMP302', DATE '2027-01-19', TIME '09:00:00', TIME '12:00:00', 2
        UNION ALL SELECT 2, 'COMP305', DATE '2027-01-20', TIME '14:00:00', TIME '17:00:00', 2) v
  WHERE NOT EXISTS (SELECT 1 FROM room_allocations ra
                     WHERE ra.room_id = v.room_id AND ra.exam_date = v.exam_date
                       AND ra.start_time = v.start_time);

INSERT IGNORE INTO seat_allocations (allocation_id, student_reg_no, seat_number)
SELECT ra.allocation_id, v.reg, v.seat
  FROM (SELECT 'INP15/0020/22' AS reg, 'COMP301' AS unit, 1 AS seat
        UNION ALL SELECT 'INP15/0021/22', 'COMP301', 2
        UNION ALL SELECT 'INP15/0035/22', 'COMP301', 3
        UNION ALL SELECT 'INP15/0020/22', 'COMP302', 1) v
  JOIN room_allocations ra ON ra.unit_code = v.unit;

INSERT INTO complaints (student_reg_no, unit_code, message)
SELECT 'INP15/0021/22', 'COMP302', 'Please recheck my exam script for Software Engineering.'
 WHERE NOT EXISTS (SELECT 1 FROM complaints
                    WHERE student_reg_no = 'INP15/0021/22' AND unit_code = 'COMP302');

INSERT IGNORE INTO users (username, password_hash, role_code, student_reg_no, staff_id, must_change_password) VALUES
 ('admin',    '$2a$10$90JV.XkO5dUBF9tI/xk7G.h.ADtWE0q.W8KX7G/N2kXDeGLCrY/1.', 'Admin',   NULL,            NULL, 1),
 ('hod.cs',   '$2a$10$90JV.XkO5dUBF9tI/xk7G.h.ADtWE0q.W8KX7G/N2kXDeGLCrY/1.', 'HoD',     NULL,            1,    1),
 ('lecturer', '$2a$10$90JV.XkO5dUBF9tI/xk7G.h.ADtWE0q.W8KX7G/N2kXDeGLCrY/1.', 'Staff',   NULL,            2,    1),
 ('INP15/0020/22', '$2a$10$90JV.XkO5dUBF9tI/xk7G.h.ADtWE0q.W8KX7G/N2kXDeGLCrY/1.', 'Student', 'INP15/0020/22', NULL, 1),
 ('INP15/0021/22', '$2a$10$90JV.XkO5dUBF9tI/xk7G.h.ADtWE0q.W8KX7G/N2kXDeGLCrY/1.', 'Student', 'INP15/0021/22', NULL, 1);

-- ============================================================================
--  9. VERIFICATION
-- ============================================================================

SELECT COUNT(*) AS table_count
  FROM information_schema.tables
 WHERE table_schema = 'university_db' AND table_type = 'BASE TABLE';

SELECT COUNT(*) AS view_count
  FROM information_schema.views
 WHERE table_schema = 'university_db';
