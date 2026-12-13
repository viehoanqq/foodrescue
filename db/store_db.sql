-- MySQL dump 10.13  Distrib 8.4.13, for Linux (x86_64)
--
-- Host: localhost    Database: store_db
-- ------------------------------------------------------
-- Server version	8.4.13

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Current Database: `store_db`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `store_db` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `store_db`;

--
-- Table structure for table `flyway_schema_history`
--

DROP TABLE IF EXISTS `flyway_schema_history`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `flyway_schema_history` (
  `installed_rank` int NOT NULL,
  `version` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `description` varchar(200) COLLATE utf8mb4_unicode_ci NOT NULL,
  `type` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `script` varchar(1000) COLLATE utf8mb4_unicode_ci NOT NULL,
  `checksum` int DEFAULT NULL,
  `installed_by` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `installed_on` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `execution_time` int NOT NULL,
  `success` tinyint(1) NOT NULL,
  PRIMARY KEY (`installed_rank`),
  KEY `flyway_schema_history_s_idx` (`success`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `flyway_schema_history`
--

LOCK TABLES `flyway_schema_history` WRITE;
/*!40000 ALTER TABLE `flyway_schema_history` DISABLE KEYS */;
INSERT INTO `flyway_schema_history` VALUES (1,'1','baseline','SQL','V1__baseline.sql',-861204954,'store_app','2026-12-10 12:41:38',207,1),(2,'2','outbox claim','SQL','V2__outbox_claim.sql',-378309515,'store_app','2026-12-10 12:41:39',107,1),(3,'3','store aggregate version','SQL','V3__store_aggregate_version.sql',-2004407330,'store_app','2026-12-10 12:41:39',111,1),(4,'4','store updated at','SQL','V4__store_updated_at.sql',1488752168,'store_app','2026-12-10 12:41:39',146,1),(5,'5','review customer name','SQL','V5__review_customer_name.sql',-1389154399,'store_app','2026-12-10 12:41:39',127,1);
/*!40000 ALTER TABLE `flyway_schema_history` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `inbox_events`
--

DROP TABLE IF EXISTS `inbox_events`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `inbox_events` (
  `consumer_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `event_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `processed_at` datetime(6) NOT NULL,
  PRIMARY KEY (`consumer_name`,`event_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `inbox_events`
--

LOCK TABLES `inbox_events` WRITE;
/*!40000 ALTER TABLE `inbox_events` DISABLE KEYS */;
/*!40000 ALTER TABLE `inbox_events` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `outbox_events`
--

DROP TABLE IF EXISTS `outbox_events`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `outbox_events` (
  `event_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `aggregate_type` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `aggregate_id` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `aggregate_version` bigint NOT NULL,
  `event_type` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `schema_version` int NOT NULL DEFAULT '1',
  `payload` json NOT NULL,
  `occurred_at` datetime(6) NOT NULL,
  `published_at` datetime(6) DEFAULT NULL,
  `attempts` int NOT NULL DEFAULT '0',
  `next_attempt_at` datetime(6) DEFAULT NULL,
  `last_error` text COLLATE utf8mb4_unicode_ci,
  `claim_token` char(36) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `claim_until` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`event_id`),
  KEY `idx_outbox_pending` (`published_at`,`next_attempt_at`,`occurred_at`),
  KEY `idx_outbox_claim` (`published_at`,`next_attempt_at`,`claim_until`,`occurred_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `outbox_events`
--

LOCK TABLES `outbox_events` WRITE;
/*!40000 ALTER TABLE `outbox_events` DISABLE KEYS */;
INSERT INTO `outbox_events` VALUES ('11d4b1f7-f45e-4676-a97c-8c8da28a2875','Store','2',4,'store.profile-changed.v1',1,'{\"actorId\": 8, \"eventId\": \"11d4b1f7-f45e-4676-a97c-8c8da28a2875\", \"payload\": {\"name\": \"Saigon Bistro - Pasta & Burger\", \"phone\": \"0909190396\", \"rating\": 5.0, \"status\": \"APPROVED\", \"address\": \"01 Công xã Paris, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh\", \"ownerId\": 4, \"storeId\": 2, \"version\": 4, \"imageUrl\": \"/uploads/images/07dea005-fed8-4a10-a9aa-ecfb602ebc77.jpg\", \"latitude\": 10.779785, \"openTime\": \"09:00:00\", \"changedAt\": \"2026-12-10T16:40:11.312736304Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.699018, \"description\": \"Chuyên phục vụ các món ăn phong cách Âu - Mỹ chuẩn vị như Mì Ý sốt bò bằm, Mì Ý kem nấm, Hamburger bò phô mai nướng cùng khoai tây chiên và các loại nước giải khát. Nguyên liệu tươi ngon mỗi ngày, đóng gói cẩn thận giữ trọn độ nóng giòn khi giao hàng.\", \"reviewCount\": 2}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T16:40:11.312814588Z\", \"aggregateId\": \"2\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"76c018c7-243b-460d-b589-7ce79ee8aae6\", \"schemaVersion\": 1, \"aggregateVersion\": 4}','2026-12-10 23:40:11.312815','2026-12-10 23:40:12.168756',1,NULL,NULL,NULL,NULL),('262df316-9722-46df-83d4-9ddedd9559c7','Store','3',1,'store.profile-changed.v1',1,'{\"actorId\": 9, \"eventId\": \"262df316-9722-46df-83d4-9ddedd9559c7\", \"payload\": {\"name\": \"Cơm tấm 36\", \"phone\": \"0396087467\", \"rating\": 0, \"status\": \"PENDING\", \"address\": \"2 Chung cư Gò Dầu 2 Lô A, 378 Tân Sơn Nhì, Tân Sơn Nhì, TP. Hồ Chí Minh\", \"ownerId\": 9, \"storeId\": 3, \"version\": 1, \"imageUrl\": \"/uploads/images/a7cd2a67-5b1d-4400-aeef-db7b37740ffd.jpg\", \"latitude\": 10.79498, \"openTime\": \"05:30:00\", \"changedAt\": \"2026-12-11T01:33:30.699267713Z\", \"closeTime\": \"17:45:00\", \"longitude\": 106.63157, \"description\": \"Bán cơm tấm với toping sườn, bì, chả, trứng\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-11T01:33:30.699698019Z\", \"aggregateId\": \"3\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"350c3045-88b1-4b43-8b10-a5fd359e1b74\", \"schemaVersion\": 1, \"aggregateVersion\": 1}','2026-12-11 08:33:30.699698','2026-12-11 08:33:30.978425',1,NULL,NULL,NULL,NULL),('2741e047-48f1-4d15-8cb6-f053087cbbf4','Store','3',2,'store.status-changed.v1',1,'{\"actorId\": 1, \"eventId\": \"2741e047-48f1-4d15-8cb6-f053087cbbf4\", \"payload\": {\"status\": \"APPROVED\", \"ownerId\": 9, \"storeId\": 3, \"version\": 2, \"latitude\": 10.79498, \"changedAt\": \"2026-12-11T01:35:58.049356524Z\", \"longitude\": 106.63157, \"commissionRate\": 15}, \"eventType\": \"store.status-changed.v1\", \"occurredAt\": \"2026-12-11T01:35:58.049557959Z\", \"aggregateId\": \"3\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"9215bea6-57c2-4609-a1b5-aad392317f07\", \"schemaVersion\": 1, \"aggregateVersion\": 2}','2026-12-11 08:35:58.049558','2026-12-11 08:35:58.344904',1,NULL,NULL,NULL,NULL),('2dd799da-f0c7-4c0d-a945-04d4d8c6fd67','Store','1',5,'store.profile-changed.v1',1,'{\"actorId\": 1, \"eventId\": \"2dd799da-f0c7-4c0d-a945-04d4d8c6fd67\", \"payload\": {\"name\": \"Bánh bao Thọ Phát\", \"phone\": \"0961589023\", \"rating\": 0, \"status\": \"APPROVED\", \"address\": \"532C Xô Viết Nghệ Tĩnh\", \"ownerId\": 3, \"storeId\": 1, \"version\": 5, \"imageUrl\": \"/uploads/images/55c3add3-0174-4c85-9c4a-3cd0098c6ee1.jpg\", \"latitude\": 10.7994, \"openTime\": \"06:00:00\", \"changedAt\": \"2026-12-10T13:43:13.080190707Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.7181, \"description\": \"Bánh bao Thọ Phát chuyên cung cấp các dòng bánh bao truyền thống, bánh bao nhân thịt trứng cút, bánh bao xá xíu, bánh bao chay và bánh ngọt hấp nóng mỗi ngày. Tham gia nền tảng giải cứu thực phẩm, cửa hàng cam kết chỉ mở bán các mẻ bánh mới sản xuất trong ngày, đảm bảo vệ sinh an toàn thực phẩm, vỏ bánh mềm xốp và nhân đậm đà với mức giá ưu đãi vào khung giờ cuối ngày nhằm giảm thiểu lãng phí thực phẩm.\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T13:43:13.080223197Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"e2f2aa9d-28cc-42a3-98b8-28fdaaa6ccac\", \"schemaVersion\": 1, \"aggregateVersion\": 5}','2026-12-10 20:43:13.080223','2026-12-10 20:43:13.790266',1,NULL,NULL,NULL,NULL),('32a21448-8832-4950-8960-c5fba8df1aec','Store','1',4,'audit.action.v1',1,'{\"actorId\": 3, \"eventId\": \"32a21448-8832-4950-8960-c5fba8df1aec\", \"payload\": {\"action\": \"STORE_PROFILE_UPDATED\", \"detail\": \"Store profile updated\", \"entityId\": 1, \"entityType\": \"STORE\"}, \"eventType\": \"audit.action.v1\", \"occurredAt\": \"2026-12-10T13:38:30.958511017Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"c7121393-3a63-4bcd-8ab8-8d45618880d0\", \"schemaVersion\": 1, \"aggregateVersion\": 4}','2026-12-10 20:38:30.958511','2026-12-10 20:38:31.065260',1,NULL,NULL,NULL,NULL),('483007c9-2f62-4024-99f6-3bb6dd027a52','Store','2',2,'audit.action.v1',1,'{\"actorId\": 1, \"eventId\": \"483007c9-2f62-4024-99f6-3bb6dd027a52\", \"payload\": {\"action\": \"STORE_APPROVED\", \"detail\": \"status=APPROVED\", \"entityId\": 2, \"entityType\": \"STORE\"}, \"eventType\": \"audit.action.v1\", \"occurredAt\": \"2026-12-10T14:14:19.347262251Z\", \"aggregateId\": \"2\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"41953413-fcea-46ca-99c5-7925b25ec254\", \"schemaVersion\": 1, \"aggregateVersion\": 2}','2026-12-10 21:14:19.347262','2026-12-10 21:14:19.950800',1,NULL,NULL,NULL,NULL),('4f3d2d69-3ef5-4447-a936-626d1f89e201','Store','1',1,'store.profile-changed.v1',1,'{\"actorId\": 3, \"eventId\": \"4f3d2d69-3ef5-4447-a936-626d1f89e201\", \"payload\": {\"name\": \"Bánh bao thọ phát\", \"phone\": \"0961589023\", \"rating\": 0, \"status\": \"PENDING\", \"address\": \"532C Xô Viết Nghệ Tĩnh\", \"ownerId\": 3, \"storeId\": 1, \"version\": 1, \"imageUrl\": \"/uploads/images/55c3add3-0174-4c85-9c4a-3cd0098c6ee1.jpg\", \"latitude\": 10.7994, \"openTime\": \"06:00:00\", \"changedAt\": \"2026-12-10T13:33:45.415116725Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.7181, \"description\": \"Bánh bao Thọ Phát chuyên cung cấp các dòng bánh bao truyền thống, bánh bao nhân thịt trứng cút, bánh bao xá xíu, bánh bao chay và bánh ngọt hấp nóng mỗi ngày. Tham gia nền tảng giải cứu thực phẩm, cửa hàng cam kết chỉ mở bán các mẻ bánh mới sản xuất trong ngày, đảm bảo vệ sinh an toàn thực phẩm, vỏ bánh mềm xốp và nhân đậm đà với mức giá ưu đãi vào khung giờ cuối ngày nhằm giảm thiểu lãng phí thực phẩm.\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T13:33:45.415420259Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"3e5221a6-c366-4c5a-a2f6-5a471575f94b\", \"schemaVersion\": 1, \"aggregateVersion\": 1}','2026-12-10 20:33:45.415420','2026-12-10 20:33:46.222652',1,NULL,NULL,NULL,NULL),('5df9c7e3-dc0b-4e8b-8698-2cab0e996a94','Store','3',2,'store.profile-changed.v1',1,'{\"actorId\": 1, \"eventId\": \"5df9c7e3-dc0b-4e8b-8698-2cab0e996a94\", \"payload\": {\"name\": \"Cơm tấm 36\", \"phone\": \"0396087467\", \"rating\": 0, \"status\": \"APPROVED\", \"address\": \"2 Chung cư Gò Dầu 2 Lô A, 378 Tân Sơn Nhì, Tân Sơn Nhì, TP. Hồ Chí Minh\", \"ownerId\": 9, \"storeId\": 3, \"version\": 2, \"imageUrl\": \"/uploads/images/a7cd2a67-5b1d-4400-aeef-db7b37740ffd.jpg\", \"latitude\": 10.79498, \"openTime\": \"05:30:00\", \"changedAt\": \"2026-12-11T01:35:58.065236132Z\", \"closeTime\": \"17:45:00\", \"longitude\": 106.63157, \"description\": \"Bán cơm tấm với toping sườn, bì, chả, trứng\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-11T01:35:58.065268632Z\", \"aggregateId\": \"3\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"9215bea6-57c2-4609-a1b5-aad392317f07\", \"schemaVersion\": 1, \"aggregateVersion\": 2}','2026-12-11 08:35:58.065269','2026-12-11 08:35:58.356409',1,NULL,NULL,NULL,NULL),('679acba0-0645-4bde-8b6b-edcd1c83db3d','Store','2',2,'store.status-changed.v1',1,'{\"actorId\": 1, \"eventId\": \"679acba0-0645-4bde-8b6b-edcd1c83db3d\", \"payload\": {\"status\": \"APPROVED\", \"ownerId\": 4, \"storeId\": 2, \"version\": 2, \"latitude\": 10.779785, \"changedAt\": \"2026-12-10T14:14:19.317412203Z\", \"longitude\": 106.699018, \"commissionRate\": 15}, \"eventType\": \"store.status-changed.v1\", \"occurredAt\": \"2026-12-10T14:14:19.317634607Z\", \"aggregateId\": \"2\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"41953413-fcea-46ca-99c5-7925b25ec254\", \"schemaVersion\": 1, \"aggregateVersion\": 2}','2026-12-10 21:14:19.317635','2026-12-10 21:14:19.927093',1,NULL,NULL,NULL,NULL),('97e852dd-8bd7-4d02-818a-1690b2260c18','Store','1',7,'store.profile-changed.v1',1,'{\"actorId\": 5, \"eventId\": \"97e852dd-8bd7-4d02-818a-1690b2260c18\", \"payload\": {\"name\": \"Bánh bao Thọ Phát\", \"phone\": \"0961589023\", \"rating\": 5.0, \"status\": \"APPROVED\", \"address\": \"532C Xô Viết Nghệ Tĩnh\", \"ownerId\": 3, \"storeId\": 1, \"version\": 7, \"imageUrl\": \"/uploads/images/55c3add3-0174-4c85-9c4a-3cd0098c6ee1.jpg\", \"latitude\": 10.7994, \"openTime\": \"06:00:00\", \"changedAt\": \"2026-12-10T14:05:31.903174855Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.7181, \"description\": \"Bánh bao Thọ Phát chuyên cung cấp các dòng bánh bao truyền thống, bánh bao nhân thịt trứng cút, bánh bao xá xíu, bánh bao chay và bánh ngọt hấp nóng mỗi ngày. Tham gia nền tảng giải cứu thực phẩm, cửa hàng cam kết chỉ mở bán các mẻ bánh mới sản xuất trong ngày, đảm bảo vệ sinh an toàn thực phẩm, vỏ bánh mềm xốp và nhân đậm đà với mức giá ưu đãi vào khung giờ cuối ngày nhằm giảm thiểu lãng phí thực phẩm.\", \"reviewCount\": 1}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T14:05:31.903396418Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"67217266-449c-4de9-b113-0a74ce3c43ac\", \"schemaVersion\": 1, \"aggregateVersion\": 7}','2026-12-10 21:05:31.903396','2026-12-10 21:05:32.242898',1,NULL,NULL,NULL,NULL),('a61ac6d8-beb4-43e7-ba62-9ebbae0765b8','Store','2',3,'store.profile-changed.v1',1,'{\"actorId\": 8, \"eventId\": \"a61ac6d8-beb4-43e7-ba62-9ebbae0765b8\", \"payload\": {\"name\": \"Saigon Bistro - Pasta & Burger\", \"phone\": \"0909190396\", \"rating\": 5.0, \"status\": \"APPROVED\", \"address\": \"01 Công xã Paris, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh\", \"ownerId\": 4, \"storeId\": 2, \"version\": 3, \"imageUrl\": \"/uploads/images/07dea005-fed8-4a10-a9aa-ecfb602ebc77.jpg\", \"latitude\": 10.779785, \"openTime\": \"09:00:00\", \"changedAt\": \"2026-12-10T16:33:19.237333456Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.699018, \"description\": \"Chuyên phục vụ các món ăn phong cách Âu - Mỹ chuẩn vị như Mì Ý sốt bò bằm, Mì Ý kem nấm, Hamburger bò phô mai nướng cùng khoai tây chiên và các loại nước giải khát. Nguyên liệu tươi ngon mỗi ngày, đóng gói cẩn thận giữ trọn độ nóng giòn khi giao hàng.\", \"reviewCount\": 1}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T16:33:19.237617522Z\", \"aggregateId\": \"2\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"b3e06397-2f9e-4067-8f15-84f2830c6069\", \"schemaVersion\": 1, \"aggregateVersion\": 3}','2026-12-10 23:33:19.237618','2026-12-10 23:33:19.464625',1,NULL,NULL,NULL,NULL),('a61cc69b-0b6e-459f-ab9a-312d1374b432','Store','1',2,'audit.action.v1',1,'{\"actorId\": 1, \"eventId\": \"a61cc69b-0b6e-459f-ab9a-312d1374b432\", \"payload\": {\"action\": \"STORE_APPROVED\", \"detail\": \"status=APPROVED\", \"entityId\": 1, \"entityType\": \"STORE\"}, \"eventType\": \"audit.action.v1\", \"occurredAt\": \"2026-12-10T13:34:26.577089046Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"5a08f7a9-cc31-4f94-939d-dc6ec3767cf7\", \"schemaVersion\": 1, \"aggregateVersion\": 2}','2026-12-10 20:34:26.577089','2026-12-10 20:34:27.388970',1,NULL,NULL,NULL,NULL),('ac28447f-ad50-4a88-99e3-11bd66f11032','Store','2',5,'store.profile-changed.v1',1,'{\"actorId\": 5, \"eventId\": \"ac28447f-ad50-4a88-99e3-11bd66f11032\", \"payload\": {\"name\": \"Saigon Bistro - Pasta & Burger\", \"phone\": \"0909190396\", \"rating\": 5.0, \"status\": \"APPROVED\", \"address\": \"01 Công xã Paris, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh\", \"ownerId\": 4, \"storeId\": 2, \"version\": 5, \"imageUrl\": \"/uploads/images/07dea005-fed8-4a10-a9aa-ecfb602ebc77.jpg\", \"latitude\": 10.779785, \"openTime\": \"09:00:00\", \"changedAt\": \"2026-12-10T16:57:00.346990107Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.699018, \"description\": \"Chuyên phục vụ các món ăn phong cách Âu - Mỹ chuẩn vị như Mì Ý sốt bò bằm, Mì Ý kem nấm, Hamburger bò phô mai nướng cùng khoai tây chiên và các loại nước giải khát. Nguyên liệu tươi ngon mỗi ngày, đóng gói cẩn thận giữ trọn độ nóng giòn khi giao hàng.\", \"reviewCount\": 3}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T16:57:00.347031189Z\", \"aggregateId\": \"2\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"722c3365-fbb1-4ca9-a634-608d6bb94d7b\", \"schemaVersion\": 1, \"aggregateVersion\": 5}','2026-12-10 23:57:00.347031','2026-12-10 23:57:01.070754',1,NULL,NULL,NULL,NULL),('ae4bc0c5-e990-43ed-ab16-64ecd56c6e8f','Store','1',4,'store.profile-changed.v1',1,'{\"actorId\": 3, \"eventId\": \"ae4bc0c5-e990-43ed-ab16-64ecd56c6e8f\", \"payload\": {\"name\": \"Bánh bao thọ phát\", \"phone\": \"0961589023\", \"rating\": 0, \"status\": \"APPROVED\", \"address\": \"532C Xô Viết Nghệ Tĩnh\", \"ownerId\": 3, \"storeId\": 1, \"version\": 4, \"imageUrl\": \"/uploads/images/55c3add3-0174-4c85-9c4a-3cd0098c6ee1.jpg\", \"latitude\": 10.7994, \"openTime\": \"06:00:00\", \"changedAt\": \"2026-12-10T13:38:30.955674298Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.7181, \"description\": \"Bánh bao Thọ Phát chuyên cung cấp các dòng bánh bao truyền thống, bánh bao nhân thịt trứng cút, bánh bao xá xíu, bánh bao chay và bánh ngọt hấp nóng mỗi ngày. Tham gia nền tảng giải cứu thực phẩm, cửa hàng cam kết chỉ mở bán các mẻ bánh mới sản xuất trong ngày, đảm bảo vệ sinh an toàn thực phẩm, vỏ bánh mềm xốp và nhân đậm đà với mức giá ưu đãi vào khung giờ cuối ngày nhằm giảm thiểu lãng phí thực phẩm.\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T13:38:30.955725938Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"c7121393-3a63-4bcd-8ab8-8d45618880d0\", \"schemaVersion\": 1, \"aggregateVersion\": 4}','2026-12-10 20:38:30.955726','2026-12-10 20:38:31.055709',1,NULL,NULL,NULL,NULL),('af6c8487-05e2-4f60-8344-cd2cc0b1dcd8','Store','3',2,'audit.action.v1',1,'{\"actorId\": 1, \"eventId\": \"af6c8487-05e2-4f60-8344-cd2cc0b1dcd8\", \"payload\": {\"action\": \"STORE_APPROVED\", \"detail\": \"status=APPROVED\", \"entityId\": 3, \"entityType\": \"STORE\"}, \"eventType\": \"audit.action.v1\", \"occurredAt\": \"2026-12-11T01:35:58.071889609Z\", \"aggregateId\": \"3\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"9215bea6-57c2-4609-a1b5-aad392317f07\", \"schemaVersion\": 1, \"aggregateVersion\": 2}','2026-12-11 08:35:58.071890','2026-12-11 08:35:58.363741',1,NULL,NULL,NULL,NULL),('b25dc617-caa9-4e08-b5f4-a38c8ba31dfd','Store','1',6,'store.profile-changed.v1',1,'{\"actorId\": 3, \"eventId\": \"b25dc617-caa9-4e08-b5f4-a38c8ba31dfd\", \"payload\": {\"name\": \"Bánh bao Thọ Phát\", \"phone\": \"0961589023\", \"rating\": 0, \"status\": \"APPROVED\", \"address\": \"532C Xô Viết Nghệ Tĩnh\", \"ownerId\": 3, \"storeId\": 1, \"version\": 6, \"imageUrl\": \"/uploads/images/55c3add3-0174-4c85-9c4a-3cd0098c6ee1.jpg\", \"latitude\": 10.7994, \"openTime\": \"06:00:00\", \"changedAt\": \"2026-12-10T13:45:49.564540455Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.7181, \"description\": \"Bánh bao Thọ Phát chuyên cung cấp các dòng bánh bao truyền thống, bánh bao nhân thịt trứng cút, bánh bao xá xíu, bánh bao chay và bánh ngọt hấp nóng mỗi ngày. Tham gia nền tảng giải cứu thực phẩm, cửa hàng cam kết chỉ mở bán các mẻ bánh mới sản xuất trong ngày, đảm bảo vệ sinh an toàn thực phẩm, vỏ bánh mềm xốp và nhân đậm đà với mức giá ưu đãi vào khung giờ cuối ngày nhằm giảm thiểu lãng phí thực phẩm.\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T13:45:49.564577626Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"392ddc57-a58f-4d53-b317-3383da053935\", \"schemaVersion\": 1, \"aggregateVersion\": 6}','2026-12-10 20:45:49.564578','2026-12-10 20:45:50.207785',1,NULL,NULL,NULL,NULL),('b69617df-7378-4c91-bdd6-cfecdd2e6115','Store','1',2,'store.profile-changed.v1',1,'{\"actorId\": 1, \"eventId\": \"b69617df-7378-4c91-bdd6-cfecdd2e6115\", \"payload\": {\"name\": \"Bánh bao thọ phát\", \"phone\": \"0961589023\", \"rating\": 0, \"status\": \"APPROVED\", \"address\": \"532C Xô Viết Nghệ Tĩnh\", \"ownerId\": 3, \"storeId\": 1, \"version\": 2, \"imageUrl\": \"/uploads/images/55c3add3-0174-4c85-9c4a-3cd0098c6ee1.jpg\", \"latitude\": 10.7994, \"openTime\": \"06:00:00\", \"changedAt\": \"2026-12-10T13:34:26.573980633Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.7181, \"description\": \"Bánh bao Thọ Phát chuyên cung cấp các dòng bánh bao truyền thống, bánh bao nhân thịt trứng cút, bánh bao xá xíu, bánh bao chay và bánh ngọt hấp nóng mỗi ngày. Tham gia nền tảng giải cứu thực phẩm, cửa hàng cam kết chỉ mở bán các mẻ bánh mới sản xuất trong ngày, đảm bảo vệ sinh an toàn thực phẩm, vỏ bánh mềm xốp và nhân đậm đà với mức giá ưu đãi vào khung giờ cuối ngày nhằm giảm thiểu lãng phí thực phẩm.\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T13:34:26.574014451Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"5a08f7a9-cc31-4f94-939d-dc6ec3767cf7\", \"schemaVersion\": 1, \"aggregateVersion\": 2}','2026-12-10 20:34:26.574014','2026-12-10 20:34:27.374183',1,NULL,NULL,NULL,NULL),('ba679eeb-3045-45ad-b429-1d87c0eeccd6','Store','1',3,'store.profile-changed.v1',1,'{\"actorId\": 3, \"eventId\": \"ba679eeb-3045-45ad-b429-1d87c0eeccd6\", \"payload\": {\"name\": \"Bánh bao thọ phát\", \"phone\": \"0961589023\", \"rating\": 0, \"status\": \"APPROVED\", \"address\": \"532C Xô Viết Nghệ Tĩnh\", \"ownerId\": 3, \"storeId\": 1, \"version\": 3, \"imageUrl\": \"/uploads/images/55c3add3-0174-4c85-9c4a-3cd0098c6ee1.jpg\", \"latitude\": 10.7994, \"openTime\": \"06:00:00\", \"changedAt\": \"2026-12-10T13:38:19.369926096Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.7181, \"description\": \"Bánh bao Thọ Phát chuyên cung cấp các dòng bánh bao truyền thống, bánh bao nhân thịt trứng cút, bánh bao xá xíu, bánh bao chay và bánh ngọt hấp nóng mỗi ngày. Tham gia nền tảng giải cứu thực phẩm, cửa hàng cam kết chỉ mở bán các mẻ bánh mới sản xuất trong ngày, đảm bảo vệ sinh an toàn thực phẩm, vỏ bánh mềm xốp và nhân đậm đà với mức giá ưu đãi vào khung giờ cuối ngày nhằm giảm thiểu lãng phí thực phẩm.\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T13:38:19.369946883Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"00117bd3-2b53-4ea1-a9df-04581cd7f0e5\", \"schemaVersion\": 1, \"aggregateVersion\": 3}','2026-12-10 20:38:19.369947','2026-12-10 20:38:20.005875',1,NULL,NULL,NULL,NULL),('c93a405a-bf1a-4d3a-9c86-8d628b13ef4c','Store','2',2,'store.profile-changed.v1',1,'{\"actorId\": 1, \"eventId\": \"c93a405a-bf1a-4d3a-9c86-8d628b13ef4c\", \"payload\": {\"name\": \"Saigon Bistro - Pasta & Burger\", \"phone\": \"0909190396\", \"rating\": 0, \"status\": \"APPROVED\", \"address\": \"01 Công xã Paris, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh\", \"ownerId\": 4, \"storeId\": 2, \"version\": 2, \"imageUrl\": \"/uploads/images/07dea005-fed8-4a10-a9aa-ecfb602ebc77.jpg\", \"latitude\": 10.779785, \"openTime\": \"09:00:00\", \"changedAt\": \"2026-12-10T14:14:19.340599555Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.699018, \"description\": \"Chuyên phục vụ các món ăn phong cách Âu - Mỹ chuẩn vị như Mì Ý sốt bò bằm, Mì Ý kem nấm, Hamburger bò phô mai nướng cùng khoai tây chiên và các loại nước giải khát. Nguyên liệu tươi ngon mỗi ngày, đóng gói cẩn thận giữ trọn độ nóng giòn khi giao hàng.\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T14:14:19.340662569Z\", \"aggregateId\": \"2\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"41953413-fcea-46ca-99c5-7925b25ec254\", \"schemaVersion\": 1, \"aggregateVersion\": 2}','2026-12-10 21:14:19.340663','2026-12-10 21:14:19.942001',1,NULL,NULL,NULL,NULL),('cd5e0f1f-6116-410b-b971-c59b386282ed','Store','1',5,'audit.action.v1',1,'{\"actorId\": 1, \"eventId\": \"cd5e0f1f-6116-410b-b971-c59b386282ed\", \"payload\": {\"action\": \"STORE_PROFILE_UPDATED_BY_ADMIN\", \"detail\": \"Admin updated store profile\", \"entityId\": 1, \"entityType\": \"STORE\"}, \"eventType\": \"audit.action.v1\", \"occurredAt\": \"2026-12-10T13:43:13.083176143Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"e2f2aa9d-28cc-42a3-98b8-28fdaaa6ccac\", \"schemaVersion\": 1, \"aggregateVersion\": 5}','2026-12-10 20:43:13.083176','2026-12-10 20:43:13.806861',1,NULL,NULL,NULL,NULL),('d7530447-c8ac-4e24-9703-d1234cb7f825','Store','1',6,'audit.action.v1',1,'{\"actorId\": 3, \"eventId\": \"d7530447-c8ac-4e24-9703-d1234cb7f825\", \"payload\": {\"action\": \"STORE_PROFILE_UPDATED\", \"detail\": \"Store profile updated\", \"entityId\": 1, \"entityType\": \"STORE\"}, \"eventType\": \"audit.action.v1\", \"occurredAt\": \"2026-12-10T13:45:49.567312707Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"392ddc57-a58f-4d53-b317-3383da053935\", \"schemaVersion\": 1, \"aggregateVersion\": 6}','2026-12-10 20:45:49.567313','2026-12-10 20:45:50.221336',1,NULL,NULL,NULL,NULL),('da0c46b6-b645-4543-ba87-ae68d34945c6','Store','3',3,'store.profile-changed.v1',1,'{\"actorId\": 10, \"eventId\": \"da0c46b6-b645-4543-ba87-ae68d34945c6\", \"payload\": {\"name\": \"Cơm tấm 36\", \"phone\": \"0396087467\", \"rating\": 5.0, \"status\": \"APPROVED\", \"address\": \"2 Chung cư Gò Dầu 2 Lô A, 378 Tân Sơn Nhì, Tân Sơn Nhì, TP. Hồ Chí Minh\", \"ownerId\": 9, \"storeId\": 3, \"version\": 3, \"imageUrl\": \"/uploads/images/a7cd2a67-5b1d-4400-aeef-db7b37740ffd.jpg\", \"latitude\": 10.79498, \"openTime\": \"05:30:00\", \"changedAt\": \"2026-12-11T01:47:49.321673532Z\", \"closeTime\": \"17:45:00\", \"longitude\": 106.63157, \"description\": \"Bán cơm tấm với toping sườn, bì, chả, trứng\", \"reviewCount\": 1}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-11T01:47:49.321717121Z\", \"aggregateId\": \"3\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"4fc49275-a3b3-4748-8fde-477c77b7daba\", \"schemaVersion\": 1, \"aggregateVersion\": 3}','2026-12-11 08:47:49.321717','2026-12-11 08:47:49.786023',1,NULL,NULL,NULL,NULL),('f4db0d6d-493c-4fc1-abb8-0bf95c5273cd','Store','2',1,'store.profile-changed.v1',1,'{\"actorId\": 4, \"eventId\": \"f4db0d6d-493c-4fc1-abb8-0bf95c5273cd\", \"payload\": {\"name\": \"Saigon Bistro - Pasta & Burger\", \"phone\": \"0909190396\", \"rating\": 0, \"status\": \"PENDING\", \"address\": \"01 Công xã Paris, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh\", \"ownerId\": 4, \"storeId\": 2, \"version\": 1, \"imageUrl\": \"/uploads/images/07dea005-fed8-4a10-a9aa-ecfb602ebc77.jpg\", \"latitude\": 10.779785, \"openTime\": \"09:00:00\", \"changedAt\": \"2026-12-10T14:12:51.938067900Z\", \"closeTime\": \"22:00:00\", \"longitude\": 106.699018, \"description\": \"Chuyên phục vụ các món ăn phong cách Âu - Mỹ chuẩn vị như Mì Ý sốt bò bằm, Mì Ý kem nấm, Hamburger bò phô mai nướng cùng khoai tây chiên và các loại nước giải khát. Nguyên liệu tươi ngon mỗi ngày, đóng gói cẩn thận giữ trọn độ nóng giòn khi giao hàng.\", \"reviewCount\": 0}, \"eventType\": \"store.profile-changed.v1\", \"occurredAt\": \"2026-12-10T14:12:51.938093953Z\", \"aggregateId\": \"2\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"a7afc775-ec2b-41bc-a8ca-db9f00322c62\", \"schemaVersion\": 1, \"aggregateVersion\": 1}','2026-12-10 21:12:51.938094','2026-12-10 21:12:52.654676',1,NULL,NULL,NULL,NULL),('f74fa0b2-8505-473e-84d0-b28f3c994760','Store','1',2,'store.status-changed.v1',1,'{\"actorId\": 1, \"eventId\": \"f74fa0b2-8505-473e-84d0-b28f3c994760\", \"payload\": {\"status\": \"APPROVED\", \"ownerId\": 3, \"storeId\": 1, \"version\": 2, \"latitude\": 10.7994, \"changedAt\": \"2026-12-10T13:34:26.560593690Z\", \"longitude\": 106.7181, \"commissionRate\": 15}, \"eventType\": \"store.status-changed.v1\", \"occurredAt\": \"2026-12-10T13:34:26.560699127Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"5a08f7a9-cc31-4f94-939d-dc6ec3767cf7\", \"schemaVersion\": 1, \"aggregateVersion\": 2}','2026-12-10 20:34:26.560699','2026-12-10 20:34:27.357298',1,NULL,NULL,NULL,NULL),('fb54ce72-bc1d-4b45-9e8f-79191c5bc334','Store','1',3,'audit.action.v1',1,'{\"actorId\": 3, \"eventId\": \"fb54ce72-bc1d-4b45-9e8f-79191c5bc334\", \"payload\": {\"action\": \"STORE_PROFILE_UPDATED\", \"detail\": \"Store profile updated\", \"entityId\": 1, \"entityType\": \"STORE\"}, \"eventType\": \"audit.action.v1\", \"occurredAt\": \"2026-12-10T13:38:19.373169033Z\", \"aggregateId\": \"1\", \"causationId\": null, \"aggregateType\": \"Store\", \"correlationId\": \"00117bd3-2b53-4ea1-a9df-04581cd7f0e5\", \"schemaVersion\": 1, \"aggregateVersion\": 3}','2026-12-10 20:38:19.373169','2026-12-10 20:38:20.016293',1,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `outbox_events` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `reviews`
--

DROP TABLE IF EXISTS `reviews`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reviews` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `customer_id` bigint NOT NULL,
  `store_id` bigint NOT NULL,
  `rating` tinyint NOT NULL,
  `comment` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `customer_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'Khách hàng',
  PRIMARY KEY (`id`),
  UNIQUE KEY `order_id` (`order_id`),
  KEY `fk_reviews_store` (`store_id`),
  CONSTRAINT `fk_reviews_store` FOREIGN KEY (`store_id`) REFERENCES `stores` (`id`),
  CONSTRAINT `chk_review_rating` CHECK ((`rating` between 1 and 5))
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `reviews`
--

LOCK TABLES `reviews` WRITE;
/*!40000 ALTER TABLE `reviews` DISABLE KEYS */;
INSERT INTO `reviews` VALUES (1,3,5,1,5,'Bánh ngon!','2026-12-10 21:05:32','0022_Nguyễn Việt Hoàng'),(2,8,8,2,5,'Ngon lắm, mỗi tội món Tây nên hơi mắc, mua trên đây được giảm giá cũng nhiều.','2026-12-10 23:33:19','Trần Nhật Thiên'),(3,7,8,2,5,'Burger ngon lắm mọi người.','2026-12-10 23:40:11','Trần Nhật Thiên'),(7,6,5,2,5,'ok','2026-12-10 23:57:00','0022_Nguyễn Việt Hoàng'),(8,20,10,3,5,'Ngon','2026-12-11 08:47:49','Hoàng Ân');
/*!40000 ALTER TABLE `reviews` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `stores`
--

DROP TABLE IF EXISTS `stores`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stores` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `owner_id` bigint NOT NULL,
  `name` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `address` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `latitude` decimal(10,8) NOT NULL,
  `longitude` decimal(11,8) NOT NULL,
  `image_url` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `license_image_url` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `open_time` time NOT NULL,
  `close_time` time NOT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `reject_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `commission_rate` decimal(5,2) NOT NULL DEFAULT '15.00',
  `bank_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `bank_account_no` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `bank_account_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `aggregate_version` bigint NOT NULL DEFAULT '1',
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `owner_id` (`owner_id`),
  KEY `idx_stores_status_geo` (`status`,`latitude`,`longitude`),
  CONSTRAINT `chk_store_rate` CHECK ((`commission_rate` between 0 and 50)),
  CONSTRAINT `chk_store_time` CHECK ((`close_time` > `open_time`))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `stores`
--

LOCK TABLES `stores` WRITE;
/*!40000 ALTER TABLE `stores` DISABLE KEYS */;
INSERT INTO `stores` VALUES (1,3,'Bánh bao Thọ Phát','Bánh bao Thọ Phát chuyên cung cấp các dòng bánh bao truyền thống, bánh bao nhân thịt trứng cút, bánh bao xá xíu, bánh bao chay và bánh ngọt hấp nóng mỗi ngày. Tham gia nền tảng giải cứu thực phẩm, cửa hàng cam kết chỉ mở bán các mẻ bánh mới sản xuất trong ngày, đảm bảo vệ sinh an toàn thực phẩm, vỏ bánh mềm xốp và nhân đậm đà với mức giá ưu đãi vào khung giờ cuối ngày nhằm giảm thiểu lãng phí thực phẩm.','0961589023','532C Xô Viết Nghệ Tĩnh',10.79940000,106.71810000,'/uploads/images/55c3add3-0174-4c85-9c4a-3cd0098c6ee1.jpg','/uploads/licenses/f5d51b38-9066-4124-b66d-f07ae3418e17.jpg','06:00:00','22:00:00','APPROVED',NULL,15.00,'MB BANK','0961589023','NGUYEN VIET HOANG','2026-12-10 20:33:45',7,'2026-12-10 21:05:31.892720'),(2,4,'Saigon Bistro - Pasta & Burger','Chuyên phục vụ các món ăn phong cách Âu - Mỹ chuẩn vị như Mì Ý sốt bò bằm, Mì Ý kem nấm, Hamburger bò phô mai nướng cùng khoai tây chiên và các loại nước giải khát. Nguyên liệu tươi ngon mỗi ngày, đóng gói cẩn thận giữ trọn độ nóng giòn khi giao hàng.','0909190396','01 Công xã Paris, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh',10.77978500,106.69901800,'/uploads/images/07dea005-fed8-4a10-a9aa-ecfb602ebc77.jpg','/uploads/licenses/e0a4645c-9de4-4080-8887-c3d0e4c4bb46.jpg','09:00:00','22:00:00','APPROVED',NULL,15.00,'Vietcombank','0071001234567','NGUYEN THIEN MINH','2026-12-10 21:12:52',5,'2026-12-10 23:57:00.339654'),(3,9,'Cơm tấm 36','Bán cơm tấm với toping sườn, bì, chả, trứng','0396087467','2 Chung cư Gò Dầu 2 Lô A, 378 Tân Sơn Nhì, Tân Sơn Nhì, TP. Hồ Chí Minh',10.79498000,106.63157000,'/uploads/images/a7cd2a67-5b1d-4400-aeef-db7b37740ffd.jpg','/uploads/licenses/17b011c5-592c-4378-bc15-77e20b7b22a4.jpg','05:30:00','17:45:00','APPROVED',NULL,15.00,'TP Bank','10007031850','Cơm tấm 36','2026-12-11 08:33:31',3,'2026-12-11 08:47:49.315061');
/*!40000 ALTER TABLE `stores` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-13 13:45:53
