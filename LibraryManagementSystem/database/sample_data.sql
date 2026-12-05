-- Library Management System - demo data: 10 books and 10 students
-- Run in MySQL Workbench (lightning bolt). Safe to run again: it first EMPTIES the
-- books, students and issue_records tables, then inserts the data below.
-- (Settings such as loan days and fine per day are NOT changed.)

USE library_db;

TRUNCATE TABLE issue_records;
TRUNCATE TABLE books;
TRUNCATE TABLE students;

INSERT INTO books (book_id, title, author, category, total_quantity, available_quantity) VALUES
  ('B001', 'Introduction to Algorithms',          'Thomas H. Cormen',     'Computer Science', 3, 3),
  ('B002', 'Clean Code',                          'Robert C. Martin',     'Programming',      2, 2),
  ('B003', 'Effective Java',                      'Joshua Bloch',         'Programming',      2, 2),
  ('B004', 'Java: The Complete Reference',        'Herbert Schildt',      'Programming',      4, 4),
  ('B005', 'Operating System Concepts',           'Abraham Silberschatz', 'Computer Science', 3, 3),
  ('B006', 'Database System Concepts',            'Abraham Silberschatz', 'Computer Science', 2, 2),
  ('B007', 'Computer Networks',                   'Andrew S. Tanenbaum',  'Networking',       2, 2),
  ('B008', 'Head First Java',                     'Kathy Sierra',         'Programming',      3, 3),
  ('B009', 'Discrete Mathematics and Its Applications', 'Kenneth H. Rosen', 'Mathematics',    3, 3),
  ('B010', 'Wings of Fire',                       'A. P. J. Abdul Kalam', 'Biography',        4, 4);

INSERT INTO students (student_id, name, registration_number, contact) VALUES
  ('S001', 'Asha Rao',        'AP24110010001', '9876500001'),
  ('S002', 'Ravi Kumar',      'AP24110010002', '9876500002'),
  ('S003', 'Sneha Reddy',     'AP24110010003', '9876500003'),
  ('S004', 'Karthik Varma',   'AP24110010004', '9876500004'),
  ('S005', 'Priya Sharma',    'AP24110010005', '9876500005'),
  ('S006', 'Arjun Naidu',     'AP24110010006', '9876500006'),
  ('S007', 'Divya Lakshmi',   'AP24110010007', '9876500007'),
  ('S008', 'Rahul Teja',      'AP24110010008', '9876500008'),
  ('S009', 'Meghana Chowdary','AP24110010009', '9876500009'),
  ('S010', 'Sai Kiran',       'AP24110010010', '9876500010');

-- Check: should show 10 and 10
SELECT (SELECT COUNT(*) FROM books)    AS books,
       (SELECT COUNT(*) FROM students) AS students;