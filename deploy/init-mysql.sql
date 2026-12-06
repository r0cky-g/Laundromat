-- Give Notification Service a database separate from the machine tables.
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4;
GRANT ALL PRIVILEGES ON notification_db.* TO 'laundry_app'@'%';
