CREATE DATABASE IF NOT EXISTS venue_booking
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'venue_app'@'localhost'
    IDENTIFIED BY 'venue_app_password';

GRANT ALL PRIVILEGES ON venue_booking.* TO 'venue_app'@'localhost';

FLUSH PRIVILEGES;
