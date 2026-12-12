-- 학기 회원 이벤트의 미완료 발행을 배포 전에 완료 처리한다 (#196)
--
-- 무엇을 하나
--   event_publication 에서 아래 세 이벤트의 미완료 행(completion_date IS NULL)을 COMPLETED 로 닫는다.
--     · SemesterMemberStatusChangedEvent
--     · SemesterMemberAdminRoleChangedEvent
--     · SemesterMemberApprovedEvent (지금은 리스너가 없어 행이 생기지 않지만 같은 이유로 함께 닫는다)
--
-- 왜 필요한가
--   #196 부터 세 이벤트의 번호는 semester_member_v3·member_v3 의 번호이고, 필드 이름도
--   semesterMemberV3Id·memberV3Id 로 바뀐다. 전환 전에 기록된 행을 그대로 두면 두 가지가 어긋난다.
--     · 바뀐 필드 이름 때문에 역직렬화된 번호가 null 이 되어 핸들러가 findById(null) 에서 실패한다.
--     · 이름이 맞더라도 semester_member_v3 번호는 1 부터 시작해 구 semester_member 번호와 겹친다.
--       재시도가 엉뚱한 회원의 V3 행을 읽고 등급을 바꿀 수 있다.
--   이 행들이 하려던 일은 구 member 의 등급 반영이고, #196 이후 구 member 에는 쓰지 않는다.
--
-- 이전 이미지로 롤백하면
--   옛 코드는 이 행들을 이미 끝난 발행으로 본다. 재시도하지 않을 뿐 기동이나 다른 이벤트 처리에는 영향이 없다.
--   닫힌 행이 반영하려던 등급은 다음 학기 롤오버(SemesterStartedEvent)가 학기 명단에서 다시 파생한다.
--
-- 멱등: completion_date IS NULL 가드라 다시 실행해도 이미 닫은 행을 건드리지 않는다.
-- event_type 은 이벤트 클래스의 전체 이름이라 단순 이름으로 LIKE 매칭한다.

UPDATE event_publication
SET completion_date = now(),
    status          = 'COMPLETED'
WHERE completion_date IS NULL
  AND (event_type LIKE '%.SemesterMemberStatusChangedEvent'
    OR event_type LIKE '%.SemesterMemberAdminRoleChangedEvent'
    OR event_type LIKE '%.SemesterMemberApprovedEvent');
