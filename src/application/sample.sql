-- Sample records, loaded only the first time the database is created.
-- Visit and bill dates are relative to today so the dashboard and reports always have data to show.
USE mediconnect;

INSERT INTO Staff (StaffID, StaffName, Password, Role) VALUES ('S002', 'Reception Desk', SHA2(CONCAT('S002', ':', 'welcome1'), 256), 'Receptionist');

INSERT INTO Doctor VALUES
  ('D001', 'Dr. Ada Okafor',    'Cardiology',       '2155550101', 'ada.okafor@pmc.org'),
  ('D002', 'Dr. James Miller',  'Paediatrics',      '2155550102', 'james.miller@pmc.org'),
  ('D003', 'Dr. Sarah Chen',    'Dermatology',      '2155550103', 'sarah.chen@pmc.org'),
  ('D004', 'Dr. Tunde Bello',   'General Practice', '2155550104', 'tunde.bello@pmc.org'),
  ('D005', 'Dr. Emily Brooks',  'Orthopaedics',     '2155550105', 'emily.brooks@pmc.org');

INSERT INTO Patient VALUES
  ('P001', 'John Carter',   '12 Walnut St, Philadelphia',   'M', 45, 'O+',  82.50, 178.00),
  ('P002', 'Mary Johnson',  '48 Pine St, Philadelphia',     'F', 32, 'A+',  64.00, 165.00),
  ('P003', 'Chidi Eze',     '7 Spruce St, Philadelphia',    'M',  8, 'B+',  27.30, 128.00),
  ('P004', 'Linda Park',    '230 Market St, Philadelphia',  'F', 61, 'AB-', 70.10, 160.00),
  ('P005', 'Ahmed Musa',    '19 Chestnut St, Philadelphia', 'M', 27, 'O-',  75.00, 182.00),
  ('P006', 'Grace Lee',     '5 Arch St, Philadelphia',      'F', 39, 'A-',  58.40, 158.00);

INSERT INTO PatientDetails VALUES
  ('V001', 'D001', 'P001', CURDATE() - INTERVAL 20 DAY, 'Chest pain',    'ECG done. Mild angina, started on medication.', 1, 150,  80),
  ('V002', 'D004', 'P002', CURDATE() - INTERVAL 14 DAY, 'Fever',         'Viral fever. Rest and fluids.',                 1,  60,   0),
  ('V003', 'D002', 'P003', CURDATE() - INTERVAL 10 DAY, 'Ear infection', 'Antibiotics for 7 days.',                       1,  80,  20),
  ('V004', 'D001', 'P001', CURDATE() - INTERVAL 6 DAY,  'Follow-up',     'Blood pressure has improved.',                  2, 100,   0),
  ('V005', 'D003', 'P004', CURDATE() - INTERVAL 3 DAY,  'Skin rash',     'Allergic dermatitis. Cream prescribed.',        1,  90,   0),
  ('V006', 'D005', 'P005', CURDATE() - INTERVAL 1 DAY,  'Knee pain',     'X-ray shows a minor strain.',                   1, 120, 150),
  ('V007', 'D004', 'P006', CURDATE(),                   'Headache',      'Migraine. Advised rest.',                       1,  60,   0),
  ('V008', 'D002', 'P003', CURDATE(),                   'Follow-up',     'Infection has cleared.',                        2,  50,   0);

INSERT INTO Bill (PatientID, BillDate, BillAmount, ModeOfPayment) VALUES
  ('P001', NOW() - INTERVAL 20 DAY, 230.00, 'Card'),
  ('P002', NOW() - INTERVAL 14 DAY,  60.00, 'Cash'),
  ('P003', NOW() - INTERVAL 2 DAY,  100.00, 'Cash');
