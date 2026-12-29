-- 제공받은 장소 JSON(이슈 #4). 장소 정보가 바뀌면 이 파일을 고치지 않고 새 버전의 SQL을 추가한다.
INSERT INTO place (id, name, building, floor, capacity, open_minute, close_minute, max_booking_minutes, requires_approval, status, note)
VALUES
    ('RM-101', '아폴로',            '본관', 3, 6,  8 * 60, 20 * 60, 120,  FALSE, 'ACTIVE',      NULL),
    ('RM-102', '제우스 (대회의실)', '본관', 3, 20, 9 * 60, 18 * 60, 240,  TRUE,  'ACTIVE',      '외부 미팅 및 전사 행사 우선 배정'),
    ('RM-201', '포커스 부스 A',     '본관', 5, 2,  0,      24 * 60, 60,   FALSE, 'ACTIVE',      '간단한 화상 통화 및 1:1 미팅용'),
    ('RM-202', '아테나',            '본관', 5, 8,  9 * 60, 19 * 60, NULL, FALSE, 'MAINTENANCE', '음향 장비 교체 작업 중'),
    -- 원본의 운영 시간은 비어 있지만, 비고에 따라 24시간으로 넣는다
    ('RM-301', '오리온',            '별관', 2, 10, 0,      24 * 60, 180,  FALSE, 'ACTIVE',      '24시간 개방');

INSERT INTO place_amenity (place_id, amenity)
VALUES
    ('RM-101', 'MONITOR'), ('RM-101', 'WHITEBOARD'), ('RM-101', 'VIDEO_CONF'),
    ('RM-102', 'PROJECTOR'), ('RM-102', 'MICROPHONE'), ('RM-102', 'VIDEO_CONF'), ('RM-102', 'WHITEBOARD'),
    ('RM-202', 'MONITOR'), ('RM-202', 'WHITEBOARD'),
    ('RM-301', 'MONITOR'), ('RM-301', 'VIDEO_CONF');
