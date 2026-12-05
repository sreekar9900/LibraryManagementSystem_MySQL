-- Library Management System - MySQL schema
-- Run once:   mysql -u root -p < database/schema.sql
-- (or open this file in MySQL Workbench and click Execute)
-- The Java program also creates the tables automatically if they are missing,
-- but the DATABASE itself must exist, so run at least the first two lines.

CREATE DATABASE IF NOT EXISTS library_db CHARACTER SET utf8mb4;
USE library_db;

CREATE TABLE IF NOT EXISTS books (
    book_id            VARCHAR(20)  NOT NULL PRIMARY KEY,
    title              VARCHAR(100) NOT NULL,
    author             VARCHAR(100) NOT NULL,
    category           VARCHAR(100) NOT NULL,
    total_quantity     INT          NOT NULL,
    available_quantity INT          NOT NULL,
    CHECK (total_quantity >= 0 AND available_quantity >= 0
           AND available_quantity <= total_quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS students (
    student_id          VARCHAR(20)  NOT NULL PRIMARY KEY,
    name                VARCHAR(100) NOT NULL,
    registration_number VARCHAR(30)  NOT NULL,
    contact             VARCHAR(100) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- No foreign keys on purpose: a book or student with only returned loans can be
-- deleted in the program, and their history must stay in this table.
CREATE TABLE IF NOT EXISTS issue_records (
    record_id   VARCHAR(20)  NOT NULL PRIMARY KEY,
    student_id  VARCHAR(20)  NOT NULL,
    book_id     VARCHAR(20)  NOT NULL,
    issue_date  DATE         NOT NULL,
    due_date    DATE         NOT NULL,
    return_date DATE         NULL,
    fine        DECIMAL(10,2) NOT NULL DEFAULT 0,
    INDEX idx_records_student (student_id),
    INDEX idx_records_book (book_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS settings (
    setting_key   VARCHAR(50)  NOT NULL PRIMARY KEY,
    setting_value VARCHAR(100) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
