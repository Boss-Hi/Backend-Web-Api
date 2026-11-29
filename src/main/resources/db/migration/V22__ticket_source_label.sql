-- 가챠권을 어디서 얻었는지(출처 이름)를 발급 때 저장한다. 기존 권은 NULL 이며 응답에서 일의 종류로 보여 준다.
ALTER TABLE `gacha_tickets`
    ADD COLUMN `source_label` VARCHAR(200) NULL COMMENT '출처 이름 (사진 미션: 장소, 일정 완료: 시군구 · 주축제)' AFTER `ref_key`;

-- 일정 완료 가챠권의 출처에 주축제 이름을 쓰기 위해 일정 기간 복사본에 주축제 이름을 남긴다. 기존 행은 NULL 이다.
ALTER TABLE `fat_itinerary_periods`
    ADD COLUMN `main_festival_title` VARCHAR(256) NULL COMMENT '주축제 이름 (출처 표시용 복사본)' AFTER `end_date`;
