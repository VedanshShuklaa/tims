-- The schema that Hibernate's ddl-auto=update created for the original version.
-- Existing databases are baselined at this version, so this file only runs on an empty database.

CREATE TABLE classrooms (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  building    VARCHAR(255),
  capacity    INT,
  room_number VARCHAR(255) NOT NULL,
  type        VARCHAR(255),
  PRIMARY KEY (id),
  UNIQUE KEY UK_ssp1pyb8wwl1yu466h9e0kk8r (room_number)
);

CREATE TABLE users (
  id       BIGINT       NOT NULL AUTO_INCREMENT,
  email    VARCHAR(255),
  name     VARCHAR(255),
  password VARCHAR(255) NOT NULL,
  role     ENUM ('ADMIN','STUDENT','TEACHER'),
  username VARCHAR(255) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY UK_r43af9ap4edm43mmtq01oddj6 (username)
);

CREATE TABLE teachers (
  department  VARCHAR(255),
  designation VARCHAR(255),
  id          BIGINT NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT FKpavufmal5lbtc60csriy8sx3 FOREIGN KEY (id) REFERENCES users (id)
);

CREATE TABLE students (
  branch   VARCHAR(255),
  bt_id    VARCHAR(255) NOT NULL,
  semester INT,
  id       BIGINT       NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY UK_c56x54xhl0kn7oqm2hju37uuf (bt_id),
  CONSTRAINT FK7xqmtv7r2eb5axni3jm0a80su FOREIGN KEY (id) REFERENCES users (id)
);

CREATE TABLE schedules (
  id              BIGINT NOT NULL AUTO_INCREMENT,
  day_of_week     ENUM ('FRIDAY','MONDAY','SATURDAY','THURSDAY','TUESDAY','WEDNESDAY'),
  end_time        TIME(6),
  is_cancelled    BIT(1),
  is_recurring    BIT(1),
  start_time      TIME(6),
  subject         VARCHAR(255),
  week_end_date   DATE,
  week_start_date DATE,
  classroom_id    BIGINT NOT NULL,
  teacher_id      BIGINT NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT FK66835t8mhqb22dmdyx8p6etjf FOREIGN KEY (teacher_id) REFERENCES teachers (id),
  CONSTRAINT FKetjivfiadf6tro4vbyxhn52cg FOREIGN KEY (classroom_id) REFERENCES classrooms (id)
);
