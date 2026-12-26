-- ============================================================
-- 冷链运输质量分析系统 数据库脚本
-- MySQL 8.x
-- ============================================================
DROP DATABASE IF EXISTS coldchain;
CREATE DATABASE coldchain DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE coldchain;

-- ----------------- 1. 系统用户 -----------------
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  username    VARCHAR(64)  NOT NULL UNIQUE,
  password    VARCHAR(128) NOT NULL COMMENT 'BCrypt加密',
  real_name   VARCHAR(64),
  role        VARCHAR(16)  NOT NULL DEFAULT 'BUSINESS' COMMENT 'ADMIN/BUSINESS',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) COMMENT '系统用户';

-- ----------------- 2. 农产品品类(温度阈值载体) -----------------
DROP TABLE IF EXISTS product_category;
CREATE TABLE product_category (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  name         VARCHAR(64)  NOT NULL UNIQUE COMMENT '品类名称',
  min_temp     DECIMAL(5,2) NOT NULL COMMENT '最低温度℃',
  max_temp     DECIMAL(5,2) NOT NULL COMMENT '最高温度℃',
  humidity_min DECIMAL(5,2) COMMENT '最低湿度%',
  humidity_max DECIMAL(5,2) COMMENT '最高湿度%',
  description  VARCHAR(255)
) COMMENT '农产品品类与温度阈值';

-- ----------------- 3. 农产品批次 -----------------
DROP TABLE IF EXISTS product_batch;
CREATE TABLE product_batch (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  batch_no        VARCHAR(64)  NOT NULL UNIQUE COMMENT '批次编号',
  product_name    VARCHAR(128) NOT NULL COMMENT '产品名称',
  category_id     BIGINT       NOT NULL COMMENT '品类ID',
  quantity        DECIMAL(12,2) NOT NULL COMMENT '数量',
  unit            VARCHAR(16)  NOT NULL DEFAULT 'kg',
  production_date DATE         NOT NULL,
  origin          VARCHAR(128) COMMENT '产地',
  shelf_life_days INT          COMMENT '保质期天数',
  status          VARCHAR(16)  NOT NULL DEFAULT 'IN_TRANSIT' COMMENT 'PRODUCED/IN_TRANSIT/DELIVERED/REJECTED',
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_batch_category FOREIGN KEY (category_id) REFERENCES product_category(id)
) COMMENT '农产品批次';

-- ----------------- 4. 运输订单 -----------------
DROP TABLE IF EXISTS transport_order;
CREATE TABLE transport_order (
  id                BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_no          VARCHAR(64)  NOT NULL UNIQUE COMMENT '订单号',
  batch_id          BIGINT       NOT NULL,
  shipper           VARCHAR(128) COMMENT '发货人',
  consignee         VARCHAR(128) COMMENT '收货人',
  origin_addr       VARCHAR(255) COMMENT '发货地',
  dest_addr         VARCHAR(255) COMMENT '收货地',
  expected_departure DATETIME    COMMENT '预计发货时间',
  expected_arrival  DATETIME     COMMENT '预计到达时间',
  status            VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/IN_TRANSIT/COMPLETED/CANCELLED',
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_order_batch FOREIGN KEY (batch_id) REFERENCES product_batch(id)
) COMMENT '运输订单';

-- ----------------- 5. 车辆信息 -----------------
DROP TABLE IF EXISTS vehicle;
CREATE TABLE vehicle (
  id               BIGINT PRIMARY KEY AUTO_INCREMENT,
  plate_no         VARCHAR(32)  NOT NULL UNIQUE COMMENT '车牌号',
  vehicle_type     VARCHAR(32)  COMMENT '车型',
  capacity         DECIMAL(10,2) COMMENT '载重量kg',
  cold_chain_flag  TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否冷链车',
  gps_device_id    VARCHAR(64)  COMMENT 'GPS设备号',
  status           VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/MAINTENANCE/RETIRED'
) COMMENT '车辆信息';

-- ----------------- 6. 司机信息 -----------------
DROP TABLE IF EXISTS driver;
CREATE TABLE driver (
  id             BIGINT PRIMARY KEY AUTO_INCREMENT,
  name           VARCHAR(64) NOT NULL,
  phone          VARCHAR(32),
  license_no     VARCHAR(64) COMMENT '驾驶证号',
  license_expiry DATE,
  status         VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
) COMMENT '司机信息';

-- ----------------- 7. 运输任务 -----------------
DROP TABLE IF EXISTS transport_task;
CREATE TABLE transport_task (
  id               BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_no          VARCHAR(64)  NOT NULL UNIQUE COMMENT '任务号',
  order_id         BIGINT       NOT NULL,
  vehicle_id       BIGINT       NOT NULL,
  driver_id        BIGINT       NOT NULL,
  actual_departure DATETIME     COMMENT '实际发货',
  actual_arrival   DATETIME     COMMENT '实际到达',
  status           VARCHAR(16)  NOT NULL DEFAULT 'PLANNED' COMMENT 'PLANNED/IN_TRANSIT/COMPLETED/ABNORMAL',
  created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_task_order   FOREIGN KEY (order_id)   REFERENCES transport_order(id),
  CONSTRAINT fk_task_vehicle  FOREIGN KEY (vehicle_id) REFERENCES vehicle(id),
  CONSTRAINT fk_task_driver  FOREIGN KEY (driver_id)  REFERENCES driver(id)
) COMMENT '运输任务';

-- ----------------- 8. 温湿度监测数据 -----------------
DROP TABLE IF EXISTS sensor_data;
CREATE TABLE sensor_data (
  id                BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id           BIGINT       NOT NULL,
  vehicle_id        BIGINT,
  batch_id          BIGINT,
  recorded_at       DATETIME     NOT NULL COMMENT '采集时间',
  temperature       DECIMAL(6,2) COMMENT '温度℃',
  humidity          DECIMAL(6,2) COMMENT '湿度%',
  is_outlier        TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否异常值',
  is_missing_filled TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否缺失填充',
  data_quality      VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL/OUTLIER/FILLED',
  CONSTRAINT fk_sensor_task FOREIGN KEY (task_id) REFERENCES transport_task(id),
  INDEX idx_sensor_task_time (task_id, recorded_at)
) COMMENT '温湿度监测数据';

-- ----------------- 9. 运输节点记录 -----------------
DROP TABLE IF EXISTS transport_node;
CREATE TABLE transport_node (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id     BIGINT       NOT NULL,
  node_name   VARCHAR(128) NOT NULL COMMENT '节点名称',
  node_type   VARCHAR(32)  COMMENT '起点/中转/装卸/终点',
  arrived_at  DATETIME     COMMENT '到达时间',
  departed_at DATETIME     COMMENT '离开时间',
  duration_min INT         COMMENT '停留分钟',
  remark      VARCHAR(255),
  CONSTRAINT fk_node_task FOREIGN KEY (task_id) REFERENCES transport_task(id)
) COMMENT '运输节点记录';

-- ----------------- 10. 货损记录 -----------------
DROP TABLE IF EXISTS cargo_damage;
CREATE TABLE cargo_damage (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id      BIGINT       NOT NULL,
  batch_id     BIGINT       NOT NULL,
  damage_type  VARCHAR(32)  COMMENT '损坏类型:温度/挤压/延误/腐败',
  damaged_qty  DECIMAL(12,2) NOT NULL,
  damage_rate  DECIMAL(6,2) COMMENT '货损率%',
  recorded_at  DATETIME     NOT NULL,
  description  VARCHAR(255),
  CONSTRAINT fk_damage_task  FOREIGN KEY (task_id)  REFERENCES transport_task(id),
  CONSTRAINT fk_damage_batch FOREIGN KEY (batch_id) REFERENCES product_batch(id)
) COMMENT '货损记录';

-- ----------------- 11. 质量异常记录 -----------------
DROP TABLE IF EXISTS quality_exception;
CREATE TABLE quality_exception (
  id             BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id        BIGINT       NOT NULL,
  batch_id       BIGINT       NOT NULL,
  exception_type VARCHAR(32)  NOT NULL COMMENT '超温/低温/湿度异常/延误/破损',
  severity       VARCHAR(16)  NOT NULL DEFAULT 'LOW' COMMENT 'LOW/MEDIUM/HIGH',
  occurred_at    DATETIME     NOT NULL,
  description    VARCHAR(255),
  handled        TINYINT(1)   NOT NULL DEFAULT 0,
  handle_remark  VARCHAR(255),
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_exception_task  FOREIGN KEY (task_id)  REFERENCES transport_task(id),
  CONSTRAINT fk_exception_batch FOREIGN KEY (batch_id) REFERENCES product_batch(id)
) COMMENT '质量异常记录';

-- ----------------- 12. AI报告 -----------------
DROP TABLE IF EXISTS ai_report;
CREATE TABLE ai_report (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id     BIGINT       NOT NULL,
  report_type VARCHAR(32)  NOT NULL DEFAULT 'TRANSPORT_QUALITY',
  content     LONGTEXT,
  model_name  VARCHAR(64),
  generated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_report_task FOREIGN KEY (task_id) REFERENCES transport_task(id)
) COMMENT 'AI运输质量报告';

-- ----------------- 13. 指标计算结果 -----------------
DROP TABLE IF EXISTS metric_result;
CREATE TABLE metric_result (
  id                   BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id              BIGINT       NOT NULL UNIQUE,
  over_temp_duration   INT          NOT NULL DEFAULT 0 COMMENT '超温时长(分钟)',
  temp_fluctuation     DECIMAL(6,2) NOT NULL DEFAULT 0 COMMENT '温度波动标准差℃',
  transport_duration   INT          NOT NULL DEFAULT 0 COMMENT '运输耗时(分钟)',
  exception_count      INT          NOT NULL DEFAULT 0 COMMENT '异常事件数量',
  damage_rate          DECIMAL(6,2) NOT NULL DEFAULT 0 COMMENT '货损率%',
  calculated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_metric_task FOREIGN KEY (task_id) REFERENCES transport_task(id)
) COMMENT '指标计算结果';

-- ============================================================
-- 初始化数据
-- ============================================================

-- 用户 (admin/123456 BCrypt, operator/123456)
INSERT INTO sys_user(username,password,real_name,role) VALUES
('admin','$2a$10$qrQkJfi.N1.usuFsLplbYeaoChWk9yanTAYsbTwBa8J49TeBHexjy','系统管理员','ADMIN'),
('operator','$2a$10$qrQkJfi.N1.usuFsLplbYeaoChWk9yanTAYsbTwBa8J49TeBHexjy','业务操作员','BUSINESS');

-- 品类阈值
INSERT INTO product_category(name,min_temp,max_temp,humidity_min,humidity_max,description) VALUES
('草莓', 0.00, 4.00, 85, 90, '草莓适宜0-4℃冷链储运'),
('叶菜类', 1.00, 6.00, 90, 95, '叶菜类1-6℃储运'),
('鲜肉', -2.00, 2.00, 80, 85, '鲜肉-2~2℃储运'),
('乳制品', 2.00, 6.00, 75, 85, '乳制品2-6℃储运');

-- 农产品批次
INSERT INTO product_batch(batch_no,product_name,category_id,quantity,unit,production_date,origin,shelf_life_days,status) VALUES
('B20261001','红颜草莓',1,1200.00,'kg','2026-10-09','丹东',7,'IN_TRANSIT'),
('B20261002','奶油生菜',2,800.00,'kg','2026-10-09','昆明',5,'IN_TRANSIT'),
('B20261003','冷鲜牛肉',3,500.00,'kg','2026-10-08','内蒙古',10,'DELIVERED');

-- 运输订单
INSERT INTO transport_order(order_no,batch_id,shipper,consignee,origin_addr,dest_addr,expected_departure,expected_arrival,status) VALUES
('T20261001',1,'丹东绿源合作社','北京华联超市','辽宁丹东','北京朝阳','2026-10-10 06:00:00','2026-10-10 18:00:00','IN_TRANSIT'),
('T20261002',2,'昆明鲜菜基地','上海盒马','云南昆明','上海浦东','2026-10-10 08:00:00','2026-10-11 08:00:00','IN_TRANSIT'),
('T20261003',3,'内蒙古牧场','天津肉联厂','内蒙古呼和浩特','天津武清','2026-10-09 05:00:00','2026-10-09 20:00:00','COMPLETED');

-- 车辆
INSERT INTO vehicle(plate_no,vehicle_type,capacity,cold_chain_flag,gps_device_id,status) VALUES
('京A12345','冷藏车4.2m',2000.00,1,'GPS-001','ACTIVE'),
('沪B67890','冷藏车6.8m',3500.00,1,'GPS-002','ACTIVE'),
('津C24680','冷藏车9.6m',8000.00,1,'GPS-003','ACTIVE');

-- 司机
INSERT INTO driver(name,phone,license_no,license_expiry,status) VALUES
('张师傅','13800000001','DL-2024-0001','2029-12-31','ACTIVE'),
('李师傅','13800000002','DL-2024-0002','2028-06-30','ACTIVE'),
('王师傅','13800000003','DL-2024-0003','2030-01-15','ACTIVE');

-- 运输任务
INSERT INTO transport_task(task_no,order_id,vehicle_id,driver_id,actual_departure,actual_arrival,status) VALUES
('TK20261001',1,1,1,'2026-10-10 06:10:00','2026-10-10 19:30:00','IN_TRANSIT'),
('TK20261002',2,2,2,'2026-10-10 08:15:00','2026-10-11 11:00:00','IN_TRANSIT'),
('TK20261003',3,3,3,'2026-10-09 05:20:00','2026-10-09 22:40:00','COMPLETED');

-- ============================================================
-- 温湿度监测数据 (任务1:草莓, 阈值0-4℃; 含正常/超温/缺失/重复/异常值)
-- 任务1: 6:10~19:30 共约13小时, 简化为关键时点采样
-- ============================================================
-- 草莓批次任务1 (vehicle_id=1, batch_id=1)
INSERT INTO sensor_data(task_id,vehicle_id,batch_id,recorded_at,temperature,humidity,is_outlier,is_missing_filled,data_quality) VALUES
(1,1,1,'2026-10-10 06:10:00',3.50,88.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 06:30:00',3.20,87.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 07:00:00',3.80,89.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 07:30:00',4.50,90.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 08:00:00',5.20,91.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 08:30:00',6.10,92.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 09:00:00',7.30,93.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 09:30:00',6.80,92.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 10:00:00',5.40,91.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 10:30:00',4.80,90.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 11:00:00',3.90,89.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 11:30:00',3.50,88.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 12:00:00',3.20,88.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 12:30:00',3.00,87.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 13:00:00',2.80,87.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 13:30:00',2.50,86.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 14:00:00',2.20,86.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 14:30:00',1.90,85.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 15:00:00',1.60,85.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 15:30:00',1.30,84.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 16:00:00',1.00,84.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 16:30:00',0.50,83.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 17:00:00',0.00,83.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 17:30:00',-0.50,82.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 18:00:00',-1.00,82.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 18:30:00',-1.50,81.5,0,0,'NORMAL'),
(1,1,1,'2026-10-10 19:00:00',-2.00,81.0,0,0,'NORMAL'),
(1,1,1,'2026-10-10 19:30:00',-2.50,80.5,0,0,'NORMAL'),
-- 重复数据(与19:00重复)
(1,1,1,'2026-10-10 19:00:00',-2.00,81.0,0,0,'NORMAL'),
-- 异常跳变值
(1,1,1,'2026-10-10 10:15:00',25.00,99.0,1,0,'OUTLIER');

-- 任务2:叶菜 阈值1-6℃
INSERT INTO sensor_data(task_id,vehicle_id,batch_id,recorded_at,temperature,humidity,is_outlier,is_missing_filled,data_quality) VALUES
(2,2,2,'2026-10-10 08:15:00',4.00,92.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 09:00:00',4.50,93.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 10:00:00',5.00,93.5,0,0,'NORMAL'),
(2,2,2,'2026-10-10 11:00:00',5.50,94.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 12:00:00',6.20,94.5,0,0,'NORMAL'),
(2,2,2,'2026-10-10 13:00:00',7.00,95.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 14:00:00',7.80,95.5,0,0,'NORMAL'),
(2,2,2,'2026-10-10 15:00:00',6.50,95.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 16:00:00',5.00,94.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 17:00:00',3.80,93.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 18:00:00',2.50,92.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 19:00:00',1.80,91.5,0,0,'NORMAL'),
(2,2,2,'2026-10-10 20:00:00',1.20,91.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 21:00:00',0.80,90.5,0,0,'NORMAL'),
(2,2,2,'2026-10-10 22:00:00',0.30,90.0,0,0,'NORMAL'),
(2,2,2,'2026-10-10 23:00:00',-0.20,89.5,0,0,'NORMAL'),
(2,2,2,'2026-10-11 00:00:00',-0.70,89.0,0,0,'NORMAL'),
(2,2,2,'2026-10-11 01:00:00',-1.20,88.5,0,0,'NORMAL'),
(2,2,2,'2026-10-11 02:00:00',-1.60,88.0,0,0,'NORMAL'),
(2,2,2,'2026-10-11 03:00:00',-2.00,87.5,0,0,'NORMAL'),
(2,2,2,'2026-10-11 04:00:00',-2.30,87.0,0,0,'NORMAL'),
(2,2,2,'2026-10-11 05:00:00',-2.50,86.5,0,0,'NORMAL'),
(2,2,2,'2026-10-11 06:00:00',-2.60,86.0,0,0,'NORMAL'),
(2,2,2,'2026-10-11 07:00:00',-2.70,85.5,0,0,'NORMAL'),
(2,2,2,'2026-10-11 08:00:00',-2.80,85.0,0,0,'NORMAL'),
(2,2,2,'2026-10-11 09:00:00',-2.90,84.5,0,0,'NORMAL'),
(2,2,2,'2026-10-11 10:00:00',-3.00,84.0,0,0,'NORMAL'),
(2,2,2,'2026-10-11 11:00:00',-3.10,83.5,0,0,'NORMAL');

-- 任务3:鲜肉 阈值-2~2℃
INSERT INTO sensor_data(task_id,vehicle_id,batch_id,recorded_at,temperature,humidity,is_outlier,is_missing_filled,data_quality) VALUES
(3,3,3,'2026-10-09 05:20:00',1.50,82.0,0,0,'NORMAL'),
(3,3,3,'2026-10-09 06:00:00',1.20,82.5,0,0,'NORMAL'),
(3,3,3,'2026-10-09 07:00:00',0.80,83.0,0,0,'NORMAL'),
(3,3,3,'2026-10-09 08:00:00',0.50,83.5,0,0,'NORMAL'),
(3,3,3,'2026-10-09 09:00:00',0.20,84.0,0,0,'NORMAL'),
(3,3,3,'2026-10-09 10:00:00',-0.10,84.5,0,0,'NORMAL'),
(3,3,3,'2026-10-09 11:00:00',-0.40,85.0,0,0,'NORMAL'),
(3,3,3,'2026-10-09 12:00:00',-0.70,85.5,0,0,'NORMAL'),
(3,3,3,'2026-10-09 13:00:00',-1.00,86.0,0,0,'NORMAL'),
(3,3,3,'2026-10-09 14:00:00',-1.30,86.5,0,0,'NORMAL'),
(3,3,3,'2026-10-09 15:00:00',-1.60,87.0,0,0,'NORMAL'),
(3,3,3,'2026-10-09 16:00:00',-1.90,87.5,0,0,'NORMAL'),
(3,3,3,'2026-10-09 17:00:00',-2.20,88.0,0,0,'NORMAL'),
(3,3,3,'2026-10-09 18:00:00',-2.50,88.5,0,0,'NORMAL'),
(3,3,3,'2026-10-09 19:00:00',-2.80,89.0,0,0,'NORMAL'),
(3,3,3,'2026-10-09 20:00:00',-3.10,89.5,0,0,'NORMAL'),
(3,3,3,'2026-10-09 21:00:00',-3.40,90.0,0,0,'NORMAL'),
(3,3,3,'2026-10-09 22:00:00',-3.70,90.5,0,0,'NORMAL'),
(3,3,3,'2026-10-09 22:40:00',-3.90,91.0,0,0,'NORMAL'),
-- 异常值跳变
(3,3,3,'2026-10-09 12:30:00',30.00,99.0,1,0,'OUTLIER');

-- ============================================================
-- 运输节点记录
-- ============================================================
INSERT INTO transport_node(task_id,node_name,node_type,arrived_at,departed_at,duration_min,remark) VALUES
(1,'丹东发货仓','起点','2026-10-10 06:00:00','2026-10-10 06:10:00',10,'装车完毕'),
(1,'沈阳中转站','中转','2026-10-10 10:00:00','2026-10-10 10:45:00',45,'休整停留'),
(1,'北京朝阳仓','终点','2026-10-10 19:30:00','2026-10-10 19:30:00',0,'到货'),
(2,'昆明发货仓','起点','2026-10-10 08:00:00','2026-10-10 08:15:00',15,'装车'),
(2,'武汉中转站','中转','2026-10-10 22:00:00','2026-10-10 23:30:00',90,'卸货分拣延误'),
(2,'上海浦东仓','终点','2026-10-11 11:00:00','2026-10-11 11:00:00',0,'到货'),
(3,'呼和浩特发货仓','起点','2026-10-09 05:00:00','2026-10-09 05:20:00',20,'装车'),
(3,'北京服务区','中转','2026-10-09 13:00:00','2026-10-09 14:00:00',60,'休整'),
(3,'天津武清仓','终点','2026-10-09 22:40:00','2026-10-09 22:40:00',0,'到货');

-- ============================================================
-- 货损记录
-- ============================================================
INSERT INTO cargo_damage(task_id,batch_id,damage_type,damaged_qty,damage_rate,recorded_at,description) VALUES
(1,1,'温度',60.00,5.00,'2026-10-10 19:30:00','途中超温段导致部分草莓软化'),
(1,1,'低温',15.00,1.25,'2026-10-10 19:30:00','末端温度过低冻伤'),
(2,2,'延误',40.00,5.00,'2026-10-11 11:00:00','武汉中转延误导致部分叶菜萎蔫'),
(3,3,'温度',10.00,2.00,'2026-10-09 22:40:00','末端低温冻伤');

-- ============================================================
-- 质量异常记录
-- ============================================================
INSERT INTO quality_exception(task_id,batch_id,exception_type,severity,occurred_at,description,handled,handle_remark) VALUES
(1,1,'超温','HIGH','2026-10-10 08:00:00','08:00-10:00温度持续超过4℃上限',1,'制冷设备中途故障,已抢修'),
(1,1,'低温','MEDIUM','2026-10-10 18:00:00','18:00后温度低于0℃下限',0,NULL),
(2,2,'超温','HIGH','2026-10-10 12:00:00','12:00-14:00温度超过6℃上限',0,NULL),
(2,2,'延误','HIGH','2026-10-10 22:00:00','武汉中转站停留90分钟超出预期',1,'已与中转方沟通'),
(3,3,'低温','MEDIUM','2026-10-09 17:00:00','17:00后温度低于-2℃下限',0,NULL),
(3,3,'超温','LOW','2026-10-09 05:30:00','短时温度小幅超标',1,'正常波动');

-- ============================================================
-- 初始指标结果(供图表直接展示)
-- ============================================================
INSERT INTO metric_result(task_id,over_temp_duration,temp_fluctuation,transport_duration,exception_count,damage_rate) VALUES
(1,150,2.45,800,3,6.25),
(2,120,3.10,1605,2,5.00),
(3,180,1.38,1040,2,2.00);
