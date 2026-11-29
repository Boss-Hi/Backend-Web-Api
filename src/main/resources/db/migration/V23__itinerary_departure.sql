-- 출발 미션: 사용자가 일정의 최초 지점에서 출발을 눌렀을 때 서버가 시각을 기록한다.
ALTER TABLE `itineraries`
    ADD COLUMN `started_at` DATETIME(6) NULL COMMENT '출발 시각 (출발 미션을 누른 때). 출발 전에는 NULL' AFTER `status`;

-- 앵커 장소처럼 한국관광공사 좌표가 없는 최초 지점의 출발 지점. 운영자가 KraftAdmin 에서 관리한다.
CREATE TABLE IF NOT EXISTS `departure_points`
(
    `id`         BIGINT       NOT NULL AUTO_INCREMENT,
    `keyword`    VARCHAR(100) NOT NULL COMMENT '일정 항목 제목에 들어 있어야 하는 장소 키워드',
    `name`       VARCHAR(100) NOT NULL COMMENT '사용자에게 보여 주는 출발 지점 이름',
    `latitude`   DOUBLE       NOT NULL,
    `longitude`  DOUBLE       NOT NULL,
    `radius_m`   INT          NOT NULL COMMENT '출발 허용 반경(미터)',
    `enabled`    BIT(1)       NOT NULL,
    `created_at` DATETIME(6)  NOT NULL,
    `updated_at` DATETIME(6)  NOT NULL,
    `deleted_at` DATETIME(6)  NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_departure_points_keyword` (`keyword`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- 화성 앵커 일정의 출발 거점 "동탄 호수공원·동탄역". 좌표는 한국관광공사 장소 "동탄호수공원"(contentId 2654624)의 값이다.
-- 호수공원이 넓어 반경을 300m 로 둔다. 운영에서 실제 출발 위치에 맞게 고칠 수 있다.
INSERT INTO `departure_points` (`keyword`, `name`, `latitude`, `longitude`, `radius_m`, `enabled`, `created_at`, `updated_at`)
VALUES ('호수공원', '동탄 호수공원·동탄역', 37.170202124, 127.1077069973, 300, b'1', NOW(6), NOW(6));
