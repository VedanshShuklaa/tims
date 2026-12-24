-- occurs_on: the one calendar date a one-week booking falls on (the first MONDAY, TUESDAY... on or after
-- week_start_date). NULL means the booking repeats every week. MySQL computes it, so it cannot drift.
--
-- Both indexes serve the same question for a room or for a teacher:
-- "which active bookings are weekly, or fall inside this date range?"
-- They also cover the foreign keys, so MySQL drops the single-column indexes it had made for those.
ALTER TABLE schedules
  ADD COLUMN occurs_on DATE GENERATED ALWAYS AS (
    CASE WHEN is_recurring = b'0' THEN
      DATE_ADD(week_start_date, INTERVAL MOD(
        FIELD(day_of_week, 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY')
          - 1 - WEEKDAY(week_start_date) + 7, 7) DAY)
    END) STORED,
  ADD INDEX ix_schedules_room (classroom_id, is_cancelled, occurs_on),
  ADD INDEX ix_schedules_teacher (teacher_id, is_cancelled, occurs_on);

CREATE TABLE booking_audit (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  schedule_id BIGINT       NOT NULL,
  action      VARCHAR(20)  NOT NULL,
  actor       VARCHAR(255) NOT NULL,
  detail      VARCHAR(500),
  created_at  DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  INDEX ix_audit_schedule (schedule_id)
);
