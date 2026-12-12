-- 지운 LinearSolve 리스너 앞으로 남은 미완료 이벤트 발행을 완료 처리한다 (#192)
--
-- 무엇을 하나
--   event_publication 에서 아래 세 리스너를 대상으로 하는 미완료 행(completion_date IS NULL)을
--   COMPLETED 로 닫는다.
--     · LinearSolveTeamEventListener   (학회원 승인 → LinearSolve 팀 자동 가입)
--     · StudyProvisionEventListener    (스터디 생성·명단 변경 → LinearSolve 스터디 프로비저닝)
--     · AnnouncementSyncEventListener  (공지 생성·수정·삭제 → LinearSolve 공지 동기화)
--
-- 왜 필요한가
--   #192 에서 세 리스너를 지웠다. Modulith 레지스트리에는 그 리스너 ID 로 기록된 미완료 발행이
--   남을 수 있는데, 이제 받아 줄 리스너가 없다. StudyProvisionRequestedEvent ·
--   AnnouncementSyncRequestedEvent · AnnouncementSyncRevokedEvent 는 클래스까지 지워져
--   역직렬화도 되지 않는다. 그대로 두면 EventRetryManager 가 매시간 데드 레터 경고를 남기고,
--   운영자가 진짜 데드 레터와 구분할 수 없다.
--
-- 이전 이미지로 롤백하면
--   옛 코드는 이 행들을 이미 끝난 발행으로 본다. 재시도하지 않을 뿐 기동이나 다른 이벤트 처리에는
--   영향이 없다. 닫힌 발행이 하려던 LinearSolve 연동은 어차피 걷어내기로 한 기능이다.
--
-- 멱등: completion_date IS NULL 가드라 다시 실행해도 이미 닫은 행을 건드리지 않는다.
-- listener_id 는 리스너 메서드의 전체 시그니처 문자열이라 클래스 이름으로 LIKE 매칭한다.

UPDATE event_publication
SET completion_date = now(),
    status          = 'COMPLETED'
WHERE completion_date IS NULL
  AND (listener_id LIKE '%LinearSolveTeamEventListener%'
    OR listener_id LIKE '%StudyProvisionEventListener%'
    OR listener_id LIKE '%AnnouncementSyncEventListener%');
