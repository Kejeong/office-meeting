-- 관리자가 거절할 때 적는 사유
ALTER TABLE reservation ADD COLUMN reason VARCHAR(500);
