-- MediConnect tables. The app runs this file by itself on every start (in the database named in
-- db.properties, "mediconnect" by default), so tables are only created when they are missing.
-- Works on MySQL 8 and MariaDB (XAMPP). To run it by hand:
--   C:\xampp\mysql\bin\mysql.exe -u root mediconnect < schema.sql

CREATE TABLE IF NOT EXISTS Staff (
  StaffID    VARCHAR(4)  NOT NULL PRIMARY KEY,
  StaffName  VARCHAR(50) NOT NULL,
  Password   VARCHAR(64) NOT NULL,           -- SHA-256 hash, never the real password
  Role       VARCHAR(20) NOT NULL DEFAULT 'Receptionist'   -- Administrator, Doctor, Nurse, Receptionist, Accountant
);

CREATE TABLE IF NOT EXISTS Doctor (
  DoctorID        VARCHAR(4)  NOT NULL PRIMARY KEY,
  Name            VARCHAR(50) NOT NULL,
  Specialization  VARCHAR(50) NOT NULL,
  PhoneNo         VARCHAR(15) NOT NULL,      -- text, not int: phone numbers can start with + or 0
  EmailID         VARCHAR(30)
);

CREATE TABLE IF NOT EXISTS Patient (
  PatientID   VARCHAR(4)   NOT NULL PRIMARY KEY,
  Name        VARCHAR(50)  NOT NULL,
  Address     VARCHAR(40)  NOT NULL,
  Gender      VARCHAR(1)   NOT NULL,
  Age         INT          NOT NULL,
  BloodGroup  VARCHAR(4),
  Weight      DECIMAL(5,2),                  -- kg
  Height      DECIMAL(5,2)                   -- cm
);

CREATE TABLE IF NOT EXISTS PatientDetails (
  PatientDetailsID    VARCHAR(4)   NOT NULL PRIMARY KEY,
  DoctorID            VARCHAR(4)   NOT NULL,
  PatientID           VARCHAR(4)   NOT NULL,
  VisitDate           DATE         NOT NULL,  -- added so we can report visits on a given date
  Ailment             VARCHAR(50)  NOT NULL,
  Description         VARCHAR(150),
  CheckupVisitNumber  INT          NOT NULL,
  ConsFees            INT          NOT NULL DEFAULT 0,
  OtherExpenses       INT          NOT NULL DEFAULT 0,
  FOREIGN KEY (DoctorID)  REFERENCES Doctor(DoctorID),
  FOREIGN KEY (PatientID) REFERENCES Patient(PatientID)
);

CREATE TABLE IF NOT EXISTS Bill (
  BillID         INT           NOT NULL AUTO_INCREMENT PRIMARY KEY,
  PatientID      VARCHAR(4)    NOT NULL,
  BillDate       DATETIME      NOT NULL,
  BillAmount     DECIMAL(10,2) NOT NULL,
  ModeOfPayment  VARCHAR(6)    NOT NULL,     -- Cash, Card, Cheque or Online
  FOREIGN KEY (PatientID) REFERENCES Patient(PatientID)
);

-- First login: staff ID S001, password admin123 (change it from the app after signing in)
INSERT IGNORE INTO Staff (StaffID, StaffName, Password, Role) VALUES ('S001', 'Administrator', SHA2(CONCAT('S001', ':', 'admin123'), 256), 'Administrator');
