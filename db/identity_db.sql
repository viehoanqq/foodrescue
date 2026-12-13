-- MySQL dump 10.13  Distrib 8.4.13, for Linux (x86_64)
--
-- Host: localhost    Database: identity_db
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
-- Current Database: `identity_db`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `identity_db` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `identity_db`;

--
-- Table structure for table `audit_logs`
--

DROP TABLE IF EXISTS `audit_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `audit_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actor_id` bigint DEFAULT NULL,
  `action` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  `entity_type` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `entity_id` bigint NOT NULL,
  `amount` decimal(14,0) DEFAULT NULL,
  `detail` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_audit_actor` (`actor_id`),
  KEY `idx_audit_entity` (`entity_type`,`entity_id`),
  KEY `idx_audit_time` (`created_at`),
  CONSTRAINT `fk_audit_actor` FOREIGN KEY (`actor_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=158 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `audit_logs`
--

LOCK TABLES `audit_logs` WRITE;
/*!40000 ALTER TABLE `audit_logs` DISABLE KEYS */;
INSERT INTO `audit_logs` VALUES (1,3,'USER_REGISTERED','USER',3,NULL,'GOOGLE','2026-12-11 02:57:42'),(2,1,'STORE_APPROVED','STORE',1,NULL,'status=APPROVED','2026-12-11 03:34:27'),(3,3,'USER_PASSWORD_RESET','USER',3,NULL,'EMAIL_OTP','2026-12-11 03:37:16'),(4,3,'STORE_PROFILE_UPDATED','STORE',1,NULL,'Store profile updated','2026-12-11 03:38:20'),(5,3,'STORE_PROFILE_UPDATED','STORE',1,NULL,'Store profile updated','2026-12-11 03:38:31'),(6,3,'CATEGORY_CREATED','CATEGORY',1,NULL,'storeId=1; name=Bánh bao','2026-12-11 03:39:37'),(7,3,'CATEGORY_UPDATED','CATEGORY',1,NULL,'storeId=1; name=Bánh bao','2026-12-11 03:40:52'),(8,1,'STORE_PROFILE_UPDATED_BY_ADMIN','STORE',1,NULL,'Admin updated store profile','2026-12-11 03:43:14'),(9,3,'CATEGORY_UPDATED','CATEGORY',1,NULL,'storeId=1; name=Bánh bao','2026-12-11 03:43:35'),(10,3,'BATCH_CREATED','BATCH',1,NULL,'storeId=1; quantity=1','2026-12-11 03:44:39'),(11,4,'USER_REGISTERED','USER',4,NULL,'GOOGLE','2026-12-11 03:45:08'),(12,3,'STORE_PROFILE_UPDATED','STORE',1,NULL,'Store profile updated','2026-12-11 03:45:50'),(13,5,'USER_REGISTERED','USER',5,NULL,'GOOGLE','2026-12-11 03:54:56'),(14,5,'PAYMENT_CREATED','Payment',1,40000,NULL,'2026-12-11 03:55:22'),(15,NULL,'PAYMENT_SUCCESS','Payment',1,40000,NULL,'2026-12-11 03:55:22'),(16,3,'BATCH_CLONED','BATCH',2,NULL,'sourceBatchId=1; quantity=100','2026-12-11 03:56:20'),(17,3,'BATCH_UPDATED','BATCH',2,NULL,'storeId=1','2026-12-11 03:56:45'),(18,3,'CATEGORY_CREATED','CATEGORY',2,NULL,'storeId=1; name=Bánh Nướng','2026-12-11 03:57:15'),(19,3,'BATCH_CREATED','BATCH',3,NULL,'storeId=1; quantity=100','2026-12-11 03:57:56'),(20,3,'BATCH_UPDATED','BATCH',3,NULL,'storeId=1','2026-12-11 03:58:12'),(21,3,'BATCH_CREATED','BATCH',4,NULL,'storeId=1; quantity=100','2026-12-11 03:59:11'),(22,5,'PAYMENT_CREATED','Payment',2,90000,NULL,'2026-12-11 04:00:51'),(23,NULL,'PAYMENT_SUCCESS','Payment',2,90000,NULL,'2026-12-11 04:00:51'),(24,4,'USER_PROFILE_UPDATED','USER',4,NULL,NULL,'2026-12-11 04:01:29'),(25,5,'PAYMENT_CREATED','Payment',3,20000,NULL,'2026-12-11 04:02:28'),(26,NULL,'PAYMENT_SUCCESS','Payment',3,20000,NULL,'2026-12-11 04:02:28'),(27,4,'USER_PROFILE_UPDATED','USER',4,NULL,NULL,'2026-12-11 04:02:49'),(28,3,'STORE_STAFF_CREATED','USER',6,NULL,'storeId=1','2026-12-11 04:03:33'),(29,6,'USER_PASSWORD_CHANGED','USER',6,NULL,NULL,'2026-12-11 04:03:52'),(30,1,'USER_PASSWORD_RESET','USER',4,NULL,NULL,'2026-12-11 04:03:57'),(31,4,'USER_PASSWORD_CHANGED','USER',4,NULL,NULL,'2026-12-11 04:04:34'),(32,1,'USER_PROFILE_UPDATED','USER',1,NULL,NULL,'2026-12-11 04:06:55'),(33,3,'USER_PROFILE_UPDATED','USER',3,NULL,NULL,'2026-12-11 04:08:09'),(34,5,'USER_PROFILE_UPDATED','USER',5,NULL,NULL,'2026-12-11 04:11:57'),(35,5,'USER_PROFILE_UPDATED','USER',5,NULL,NULL,'2026-12-11 04:12:07'),(36,5,'USER_PROFILE_UPDATED','USER',5,NULL,NULL,'2026-12-11 04:12:39'),(37,1,'STORE_APPROVED','STORE',2,NULL,'status=APPROVED','2026-12-11 04:14:20'),(38,4,'CATEGORY_CREATED','CATEGORY',3,NULL,'storeId=2; name=Mì Ý (Pasta)','2026-12-11 04:18:49'),(39,4,'CATEGORY_CREATED','CATEGORY',4,NULL,'storeId=2; name=Hambuger','2026-12-11 04:19:29'),(40,4,'CATEGORY_CREATED','CATEGORY',5,NULL,'storeId=2; name=Pizza','2026-12-11 04:20:21'),(41,4,'CATEGORY_CREATED','CATEGORY',6,NULL,'storeId=2; name=Hotdog','2026-12-11 04:20:48'),(42,4,'BATCH_CREATED','BATCH',5,NULL,'storeId=2; quantity=20','2026-12-11 04:25:38'),(43,4,'BATCH_CREATED','BATCH',6,NULL,'storeId=2; quantity=12','2026-12-11 04:26:32'),(44,5,'PAYMENT_CREATED','Payment',4,20000,NULL,'2026-12-11 04:30:18'),(45,NULL,'PAYMENT_SUCCESS','Payment',4,20000,NULL,'2026-12-11 04:30:54'),(46,4,'BATCH_CREATED','BATCH',7,NULL,'storeId=2; quantity=1','2026-12-11 04:31:17'),(47,4,'BATCH_CREATED','BATCH',8,NULL,'storeId=2; quantity=2','2026-12-11 04:33:14'),(48,4,'BATCH_UPDATED','BATCH',8,NULL,'storeId=2','2026-12-11 04:33:25'),(49,4,'BATCH_UPDATED','BATCH',8,NULL,'storeId=2','2026-12-11 04:36:13'),(50,5,'PAYMENT_CREATED','Payment',5,69000,NULL,'2026-12-11 04:36:37'),(51,4,'STORE_STAFF_CREATED','USER',7,NULL,'storeId=2','2026-12-11 04:37:33'),(52,7,'USER_PASSWORD_CHANGED','USER',7,NULL,NULL,'2026-12-11 04:38:01'),(53,8,'USER_REGISTERED','USER',8,NULL,'GOOGLE','2026-12-11 04:38:33'),(54,NULL,'PAYMENT_SUCCESS','Payment',5,69000,NULL,'2026-12-11 04:39:34'),(55,8,'USER_PROFILE_UPDATED','USER',8,NULL,NULL,'2026-12-11 04:41:14'),(56,8,'USER_PROFILE_UPDATED','USER',8,NULL,NULL,'2026-12-11 04:41:36'),(57,8,'USER_PROFILE_UPDATED','USER',8,NULL,NULL,'2026-12-11 04:41:58'),(58,1,'USER_PASSWORD_RESET','USER',8,NULL,NULL,'2026-12-11 04:42:31'),(59,8,'USER_PASSWORD_CHANGED','USER',8,NULL,NULL,'2026-12-11 04:43:18'),(60,5,'PAYMENT_CREATED','Payment',6,69000,NULL,'2026-12-11 04:46:57'),(61,NULL,'PAYMENT_SUCCESS','Payment',6,69000,NULL,'2026-12-11 04:46:57'),(62,8,'PAYMENT_CREATED','Payment',7,39000,NULL,'2026-12-11 04:56:41'),(63,NULL,'PAYMENT_SUCCESS','Payment',7,39000,NULL,'2026-12-11 04:57:17'),(64,8,'PAYMENT_CREATED','Payment',8,59000,NULL,'2026-12-11 04:59:29'),(65,NULL,'PAYMENT_SUCCESS','Payment',8,59000,NULL,'2026-12-11 05:00:08'),(66,5,'PAYMENT_CREATED','Payment',9,30000,NULL,'2026-12-11 05:02:04'),(67,NULL,'PAYMENT_REVIEW_REQUIRED','Payment',9,30000,NULL,'2026-12-11 05:14:08'),(68,5,'PAYMENT_CREATED','Payment',10,59000,NULL,'2026-12-11 06:20:59'),(69,NULL,'PAYMENT_SUCCESS','Payment',10,59000,NULL,'2026-12-11 06:20:59'),(70,5,'PAYMENT_CREATED','Payment',11,20000,NULL,'2026-12-11 06:32:34'),(71,NULL,'PAYMENT_SUCCESS','Payment',11,20000,NULL,'2026-12-11 06:32:34'),(72,5,'PAYMENT_SUCCESS','ORDER',12,20000,'VNPay payment successful','2026-12-11 06:32:35'),(73,5,'PAYMENT_CREATED','Payment',12,20000,NULL,'2026-12-11 06:43:37'),(74,NULL,'PAYMENT_SUCCESS','Payment',12,20000,NULL,'2026-12-11 06:43:37'),(75,5,'PAYMENT_SUCCESS','ORDER',13,20000,'VNPay payment successful','2026-12-11 06:43:38'),(76,5,'PAYMENT_CREATED','Payment',13,40000,NULL,'2026-12-11 06:46:29'),(77,NULL,'PAYMENT_SUCCESS','Payment',13,40000,NULL,'2026-12-11 06:46:29'),(78,5,'PAYMENT_SUCCESS','ORDER',14,40000,'VNPay payment successful','2026-12-11 06:46:29'),(79,5,'PAYMENT_CREATED','Payment',14,163000,NULL,'2026-12-11 07:22:35'),(80,NULL,'PAYMENT_SUCCESS','Payment',14,163000,NULL,'2026-12-11 07:22:36'),(81,5,'PAYMENT_SUCCESS','ORDER',15,163000,'VNPay payment successful','2026-12-11 07:22:36'),(82,5,'ORDER_CANCELLED','ORDER',15,163000,'Khách hàng huỷ đơn','2026-12-11 07:41:27'),(83,5,'REFUND_REQUESTED','Refund',1,163000,NULL,'2026-12-11 07:41:27'),(84,5,'PAYMENT_CREATED','Payment',15,59000,NULL,'2026-12-11 07:53:07'),(85,NULL,'PAYMENT_SUCCESS','Payment',15,59000,NULL,'2026-12-11 07:53:07'),(86,5,'PAYMENT_SUCCESS','ORDER',16,59000,'VNPay payment successful','2026-12-11 07:53:08'),(87,5,'PAYMENT_CREATED','Payment',16,59000,NULL,'2026-12-11 07:56:46'),(88,NULL,'PAYMENT_SUCCESS','Payment',16,59000,NULL,'2026-12-11 07:56:46'),(89,5,'PAYMENT_SUCCESS','ORDER',17,59000,'VNPay payment successful','2026-12-11 07:56:46'),(90,5,'PAYMENT_CREATED','Payment',17,59000,NULL,'2026-12-11 07:59:04'),(91,NULL,'PAYMENT_SUCCESS','Payment',17,59000,NULL,'2026-12-11 07:59:04'),(92,5,'PAYMENT_SUCCESS','ORDER',18,59000,'VNPay payment successful','2026-12-11 07:59:05'),(93,5,'PAYMENT_CREATED','Payment',18,20000,NULL,'2026-12-11 08:15:12'),(94,NULL,'PAYMENT_SUCCESS','Payment',18,20000,NULL,'2026-12-11 08:15:12'),(95,5,'PAYMENT_SUCCESS','ORDER',19,20000,'VNPay payment successful','2026-12-11 08:15:12'),(96,3,'ORDER_COMPLETED','ORDER',19,20000,'Giao hàng mã QFYVDS','2026-12-11 08:16:17'),(97,3,'ORDER_COMPLETED','ORDER',14,40000,'Giao hàng mã V8STMS','2026-12-11 08:16:28'),(98,3,'ORDER_COMPLETED','ORDER',13,20000,'Giao hàng mã TXPH2P','2026-12-11 08:16:36'),(99,3,'ORDER_COMPLETED','ORDER',12,20000,'Giao hàng mã XTGB69','2026-12-11 08:16:48'),(100,3,'PAYOUT_CREATED','Payout',1,119000,NULL,'2026-12-11 08:25:01'),(101,1,'PAYOUT_PAID','Payout',1,119000,NULL,'2026-12-11 08:27:07'),(102,1,'REFUND_COMPLETED','Refund',1,163000,NULL,'2026-12-11 08:27:23'),(103,1,'PAYMENT_REVIEW_REQUIRED','Payment',9,30000,NULL,'2026-12-11 08:33:02'),(104,1,'PAYMENT_REVIEW_REQUIRED','Payment',9,30000,NULL,'2026-12-11 08:34:34'),(105,9,'USER_REGISTERED','USER',9,NULL,NULL,'2026-12-11 15:26:17'),(106,1,'STORE_APPROVED','STORE',3,NULL,'status=APPROVED','2026-12-11 15:35:58'),(107,9,'CATEGORY_CREATED','CATEGORY',7,NULL,'storeId=3; name=Cơm tấm','2026-12-11 15:37:47'),(108,9,'BATCH_CREATED','BATCH',9,NULL,'storeId=3; quantity=20','2026-12-11 15:39:07'),(109,10,'USER_REGISTERED','USER',10,NULL,NULL,'2026-12-11 15:41:15'),(110,9,'BATCH_CREATED','BATCH',10,NULL,'storeId=3; quantity=21','2026-12-11 15:42:32'),(111,10,'PAYMENT_CREATED','Payment',19,10000,NULL,'2026-12-11 15:43:06'),(112,NULL,'PAYMENT_SUCCESS','Payment',19,10000,NULL,'2026-12-11 15:44:43'),(113,10,'PAYMENT_SUCCESS','ORDER',20,10000,'VNPay payment successful','2026-12-11 15:44:43'),(114,9,'ORDER_COMPLETED','ORDER',20,10000,'Giao hàng mã X526HG','2026-12-11 15:45:54'),(115,9,'BATCH_CREATED','BATCH',11,NULL,'storeId=3; quantity=1','2026-12-11 15:46:56'),(116,9,'STORE_STAFF_CREATED','USER',11,NULL,'storeId=3','2026-12-11 15:48:37'),(117,10,'PAYMENT_CREATED','Payment',20,12000,NULL,'2026-12-11 15:49:53'),(118,NULL,'PAYMENT_SUCCESS','Payment',20,12000,NULL,'2026-12-11 15:49:53'),(119,10,'PAYMENT_SUCCESS','ORDER',21,12000,'VNPay payment successful','2026-12-11 15:49:54'),(120,10,'ORDER_CANCELLED','ORDER',21,12000,'Khách hàng huỷ đơn','2026-12-11 15:50:04'),(121,10,'REFUND_REQUESTED','Refund',2,12000,NULL,'2026-12-11 15:50:04'),(122,1,'REFUND_COMPLETED','Refund',2,12000,NULL,'2026-12-11 15:52:24'),(123,9,'PAYOUT_CREATED','Payout',2,8500,NULL,'2026-12-11 15:55:25'),(124,9,'BATCH_CLONED','BATCH',12,NULL,'sourceBatchId=10; quantity=30','2026-12-11 15:56:56'),(125,10,'PAYMENT_CREATED','Payment',21,50000,NULL,'2026-12-11 15:58:43'),(126,NULL,'PAYMENT_SUCCESS','Payment',21,50000,NULL,'2026-12-11 15:58:43'),(127,10,'PAYMENT_SUCCESS','ORDER',22,50000,'VNPay payment successful','2026-12-11 15:58:44'),(128,9,'ORDER_COMPLETED','ORDER',22,50000,'Giao hàng mã 9X9VXW','2026-12-11 15:59:00'),(129,9,'PAYOUT_CREATED','Payout',3,42500,NULL,'2026-12-11 15:59:26'),(130,1,'PAYOUT_PAID','Payout',3,42500,NULL,'2026-12-11 16:00:11'),(131,1,'PAYOUT_PAID','Payout',2,8500,NULL,'2026-12-11 16:00:17'),(132,1,'USER_PASSWORD_RESET','USER',11,NULL,NULL,'2026-12-11 16:01:03'),(133,1,'USER_LOCKED','USER',11,NULL,NULL,'2026-12-11 16:01:25'),(134,1,'USER_UNLOCKED','USER',11,NULL,NULL,'2026-12-11 16:01:29'),(135,11,'USER_PASSWORD_CHANGED','USER',11,NULL,NULL,'2026-12-11 16:02:25'),(136,12,'USER_REGISTERED','USER',12,NULL,'GOOGLE','2026-12-11 17:25:04'),(137,12,'PAYMENT_CREATED','Payment',22,12000,NULL,'2026-12-11 17:25:37'),(138,NULL,'PAYMENT_SUCCESS','Payment',22,12000,NULL,'2026-12-11 17:26:55'),(139,12,'PAYMENT_SUCCESS','ORDER',23,12000,'VNPay payment successful','2026-12-11 17:26:56'),(140,12,'ORDER_CANCELLED','ORDER',23,12000,'Khách hàng huỷ đơn','2026-12-11 17:28:10'),(141,12,'REFUND_REQUESTED','Refund',3,12000,NULL,'2026-12-11 17:28:10'),(142,12,'PAYMENT_CREATED','Payment',23,20000,NULL,'2026-12-11 17:58:05'),(143,NULL,'PAYMENT_SUCCESS','Payment',23,20000,NULL,'2026-12-11 17:58:54'),(144,12,'PAYMENT_SUCCESS','ORDER',25,20000,'VNPay payment successful','2026-12-11 17:58:55'),(145,12,'ORDER_CANCELLED','ORDER',25,20000,'Khách hàng huỷ đơn','2026-12-11 17:59:12'),(146,12,'REFUND_REQUESTED','Refund',4,20000,NULL,'2026-12-11 17:59:12'),(147,5,'PAYMENT_CREATED','Payment',24,40000,NULL,'2026-12-11 20:24:18'),(148,NULL,'PAYMENT_SUCCESS','Payment',24,40000,NULL,'2026-12-11 20:25:44'),(149,5,'PAYMENT_SUCCESS','ORDER',26,40000,'VNPay payment successful','2026-12-11 20:25:45'),(150,5,'ORDER_CANCELLED','ORDER',26,40000,'Khách hàng huỷ đơn','2026-12-11 20:26:39'),(151,5,'REFUND_REQUESTED','Refund',5,40000,NULL,'2026-12-11 20:26:39'),(152,5,'PAYMENT_CREATED','Payment',25,20000,NULL,'2026-12-11 21:39:32'),(153,NULL,'PAYMENT_SUCCESS','Payment',25,20000,NULL,'2026-12-11 21:39:56'),(154,5,'PAYMENT_SUCCESS','ORDER',27,20000,'VNPay payment successful','2026-12-11 21:39:56'),(155,3,'ORDER_COMPLETED','ORDER',27,20000,'Giao hàng mã PVQUC7','2026-12-11 21:42:14'),(156,3,'STORE_STAFF_CREATED','USER',13,NULL,'storeId=1','2026-12-11 21:42:57'),(157,13,'USER_PASSWORD_CHANGED','USER',13,NULL,NULL,'2026-12-11 21:43:36');
/*!40000 ALTER TABLE `audit_logs` ENABLE KEYS */;
UNLOCK TABLES;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`identity_app`@`%`*/ /*!50003 TRIGGER `trg_audit_no_update` BEFORE UPDATE ON `audit_logs` FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append only' */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`identity_app`@`%`*/ /*!50003 TRIGGER `trg_audit_no_delete` BEFORE DELETE ON `audit_logs` FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append only' */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `email_otps`
--

DROP TABLE IF EXISTS `email_otps`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `email_otps` (
  `otp_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `email` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `code_hash` char(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  `resend_after` datetime(6) NOT NULL,
  `attempts` int NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  PRIMARY KEY (`otp_type`,`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `email_otps`
--

LOCK TABLES `email_otps` WRITE;
/*!40000 ALTER TABLE `email_otps` DISABLE KEYS */;
INSERT INTO `email_otps` VALUES ('PASSWORD_RESET','admin@gmail.com','8cf9c41cce1023cd3b613c177e7c3c733808558cad02811360cf8d99c3a3ab57','2026-12-11 01:29:44.527995','2026-12-11 01:20:44.527995',0,'2026-12-11 01:19:44.527995'),('PASSWORD_RESET','vithoang1608@gmail.com','27a804fd383bacb8c6cd490d282191c53a108366642810b68695f0b33771b2cf','2026-12-11 13:22:46.111486','2026-12-11 13:13:46.111486',0,'2026-12-11 13:12:46.111486'),('REGISTRATION','vnstar745@gmail.com','c2efe3db66eaee4712637392040980334f8192968b1474041e3fd7bb0a44cedb','2026-12-11 01:28:49.567733','2026-12-11 01:19:49.567733',0,'2026-12-11 01:18:49.567733');
/*!40000 ALTER TABLE `email_otps` ENABLE KEYS */;
UNLOCK TABLES;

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
INSERT INTO `flyway_schema_history` VALUES (1,'1','baseline','SQL','V1__baseline.sql',-636849035,'identity_app','2026-12-10 12:41:39',280,1),(2,'2','user token version','SQL','V2__user_token_version.sql',86875420,'identity_app','2026-12-10 12:41:39',91,1),(3,'3','store status projection','SQL','V3__store_status_projection.sql',955360165,'identity_app','2026-12-10 12:41:40',35,1),(4,'4','user location','SQL','V4__user_location.sql',-2081653822,'identity_app','2026-12-10 12:41:40',50,1),(5,'5','google sign in','SQL','V5__google_sign_in.sql',829352190,'identity_app','2026-12-10 12:41:40',69,1),(6,'6','registration email otp','SQL','V6__registration_email_otp.sql',-990750264,'identity_app','2026-12-10 12:41:40',24,1),(7,'7','email otps','SQL','V7__email_otps.sql',-1228965874,'identity_app','2026-12-10 12:41:40',52,1),(8,'8','user soft delete','SQL','V8__user_soft_delete.sql',966893049,'identity_app','2026-12-10 12:41:40',106,1);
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
INSERT INTO `inbox_events` VALUES ('identity.audit','0453afff-313b-4143-82d8-4c98d9e624cb','2026-12-11 21:39:31.647333'),('identity.audit','07343b9d-ba04-4058-9dfe-b7fcab76c35c','2026-12-11 17:25:36.995438'),('identity.audit','082fd8dc-c899-4f78-a512-7855ca3354e7','2026-12-11 08:25:01.002057'),('identity.audit','0c2bfd1b-bbeb-4a3b-bea1-29de8b7a4c83','2026-12-11 07:22:35.869299'),('identity.audit','0cedff74-6e00-4694-9b57-5e541958cb29','2026-12-11 20:26:39.023216'),('identity.audit','0e0178af-7418-494e-9f01-203b254e2e05','2026-12-11 20:25:44.790811'),('identity.audit','11cabe03-43ad-4898-8493-7a9f21e2cd5d','2026-12-11 03:57:55.542117'),('identity.audit','1236d1e4-f797-43f2-ac8c-9297b17b4020','2026-12-11 15:43:05.746594'),('identity.audit','12ddfa0d-0f91-4250-b64d-13440120adfb','2026-12-11 04:59:29.372211'),('identity.audit','181bc299-b37b-471f-8662-e80870213834','2026-12-11 07:56:46.240937'),('identity.audit','1852ac93-c5a7-4609-ada5-c4926f06ae8f','2026-12-11 15:59:26.006700'),('identity.audit','1a00b9af-5e68-4464-947a-bf7e87c314da','2026-12-11 15:49:53.277277'),('identity.audit','1c419081-374f-46b5-9b6d-8638d08bf6c8','2026-12-11 06:43:37.543286'),('identity.audit','1d7366fd-32f8-40ba-a6e5-7b2792f85408','2026-12-11 04:19:29.397514'),('identity.audit','20428d69-6cce-4509-8386-a2b365bead8c','2026-12-11 04:00:51.333850'),('identity.audit','20bb77d0-fc9a-474f-a706-a64799a6f9dd','2026-12-11 16:00:11.069317'),('identity.audit','21e10bd7-6cdb-419c-a0b4-c27a451339e3','2026-12-11 04:46:56.756421'),('identity.audit','2776c758-d7fc-4179-8513-491bd5013e36','2026-12-11 07:59:04.158360'),('identity.audit','280318ed-170d-4bea-bdd2-c969c1d5f683','2026-12-11 20:25:43.932708'),('identity.audit','2891d21a-4771-453f-9283-8c79b3658736','2026-12-11 17:59:12.028719'),('identity.audit','28c9f12f-763b-4086-aab4-e923d24096f3','2026-12-11 07:53:07.377716'),('identity.audit','297c2e32-974e-4a72-847e-3c5b4d8d5233','2026-12-11 15:52:24.479379'),('identity.audit','299fdc4a-8578-4f94-96e8-13e5c5c44e03','2026-12-11 06:43:37.368472'),('identity.audit','2fe7287d-da6d-40f0-9032-abba636c3619','2026-12-11 07:59:04.178956'),('identity.audit','30640dc3-1af5-4f63-b17e-d126be976d46','2026-12-11 06:20:59.409657'),('identity.audit','317b83b0-822c-4313-ba6f-d9ba88cc88ec','2026-12-11 06:46:28.785370'),('identity.audit','32a21448-8832-4950-8960-c5fba8df1aec','2026-12-11 03:38:31.062397'),('identity.audit','367d4add-17a8-497e-9ed4-c69d74660d4d','2026-12-11 17:58:54.253110'),('identity.audit','368556c8-a9fb-4e48-ad0c-d198e0cb6c2b','2026-12-11 03:55:22.378340'),('identity.audit','36fee485-39fd-4f29-9102-8182e61fc47d','2026-12-11 15:58:42.932728'),('identity.audit','38a22c63-2d62-4bae-bbd6-f79dbddaa013','2026-12-11 21:39:55.794688'),('identity.audit','3962e0f2-bf3c-481b-9a19-e2053f55488f','2026-12-11 08:15:12.001487'),('identity.audit','3a5300f4-e3b5-44e0-8c65-4594d2762794','2026-12-11 07:53:07.598342'),('identity.audit','3a8ba923-1efc-4202-8eb5-7031cc475c44','2026-12-11 15:44:42.998412'),('identity.audit','3d323255-e2cc-4a7b-a6c9-f807fdf2716f','2026-12-11 15:49:53.626014'),('identity.audit','3ec087c9-4c1a-4166-93c6-dff942ec09cc','2026-12-11 15:58:42.946238'),('identity.audit','3f95c74b-d8e7-4d5f-967d-10bd710fc723','2026-12-11 08:34:34.021103'),('identity.audit','3fcd9eb6-8c6a-4a28-9a31-b5299bdb9757','2026-12-11 21:39:55.688084'),('identity.audit','452a4117-7be2-4d8f-b331-68bfecf4aaaa','2026-12-11 03:39:37.116889'),('identity.audit','483007c9-2f62-4024-99f6-3bb6dd027a52','2026-12-11 04:14:19.950222'),('identity.audit','49b51a91-9998-4552-bf27-ef47f0c5bfd3','2026-12-11 03:59:10.768769'),('identity.audit','4ea750e6-7081-4bd5-9ea7-116505850f40','2026-12-11 07:59:04.626985'),('identity.audit','4f1ef136-79b5-4436-800e-2ede1fcf4797','2026-12-11 04:02:27.634195'),('identity.audit','4ff48bb5-566e-4017-a591-fe5046a1be01','2026-12-11 15:56:55.686143'),('identity.audit','51bfbbc8-299f-495a-b43e-822e96af5f7f','2026-12-11 04:25:38.136691'),('identity.audit','524cfa6e-1fc1-468e-9514-e17c41ce9eeb','2026-12-11 07:22:35.543701'),('identity.audit','55eb5f23-273c-44f4-a4db-866f98f1eabe','2026-12-11 08:16:28.222079'),('identity.audit','57da83e8-e71c-4f0c-a43e-fcf50945ef44','2026-12-11 15:45:54.146163'),('identity.audit','599be2ed-c327-465d-ad8d-2708eb089fc3','2026-12-11 04:56:41.005586'),('identity.audit','59b85fc1-236b-4469-8d43-949145b05b6e','2026-12-11 03:55:22.292163'),('identity.audit','5bee784c-2696-4213-a0f6-cc272b8a3cb0','2026-12-11 08:16:17.181446'),('identity.audit','5d272005-6979-4dc8-9d20-c6e908afa0c4','2026-12-11 15:46:55.978406'),('identity.audit','5f9d5c36-d572-45e2-9e71-9b0e535fbd5c','2026-12-11 15:50:03.665457'),('identity.audit','62159d13-b2f1-4faf-b56d-2ba7b0496500','2026-12-11 07:56:45.889101'),('identity.audit','62512522-b200-4a4c-91ed-3d250220e16a','2026-12-11 04:18:49.288150'),('identity.audit','6471490d-c7f7-47ab-80fe-1c213ace1fdf','2026-12-11 08:15:11.913835'),('identity.audit','66d8ca75-e4c9-4e30-b4d9-47cd86e8b398','2026-12-11 17:26:55.508729'),('identity.audit','68e7a112-1b4b-49ae-9000-995ae835e4d5','2026-12-11 08:16:48.303684'),('identity.audit','7202e2e9-e4a0-4ed7-b8da-4b68572cc380','2026-12-11 15:58:59.708160'),('identity.audit','7480e283-4eb3-4853-8cd4-d668c3742838','2026-12-11 15:50:04.313941'),('identity.audit','749a5460-f323-4edd-8187-7f18788eedd2','2026-12-11 15:44:42.885578'),('identity.audit','74c789d2-658b-412c-8804-f45d8895a99e','2026-12-11 04:36:37.364036'),('identity.audit','7534f78a-adaf-499e-8c7f-e52341e4b995','2026-12-11 06:32:35.017826'),('identity.audit','76309020-9a69-47c6-846c-a1c711a4de21','2026-12-11 15:39:07.389083'),('identity.audit','772a0a5d-aabd-4f04-9588-d0d44ba95824','2026-12-11 21:42:14.067271'),('identity.audit','796db69a-4c16-4a5e-8c24-40429eeb1940','2026-12-11 06:32:34.387454'),('identity.audit','7d9e8ce1-3264-48ae-9d68-a4ea4be25f76','2026-12-11 03:44:38.716477'),('identity.audit','7df83720-e24f-44df-a593-42e8a6cbd8fc','2026-12-11 05:00:08.460814'),('identity.audit','81d5ceb3-f9f3-4fb6-beae-4da35eb97653','2026-12-11 03:56:45.301632'),('identity.audit','832f17a0-e7ba-48f7-8ed9-15671436ce13','2026-12-11 07:41:27.245316'),('identity.audit','83935e18-bb91-45e5-bad8-042fc2a9d739','2026-12-11 16:00:17.081520'),('identity.audit','83c3ed21-00bf-4198-8f0f-13b08080b3af','2026-12-11 04:57:17.093091'),('identity.audit','86e92d38-7a90-488b-8f0e-461640c4e758','2026-12-11 17:28:10.186931'),('identity.audit','87f8416c-9de5-419f-bd28-b88898f5f52f','2026-12-11 08:27:23.264623'),('identity.audit','88361757-6404-4afb-a0db-365aeea852bf','2026-12-11 03:57:15.411245'),('identity.audit','8934dfa1-639b-494b-b643-7725daa3ed37','2026-12-11 04:46:56.787003'),('identity.audit','8ca23164-e9c2-41e4-9bb0-3ed159806cc5','2026-12-11 08:27:07.221055'),('identity.audit','8e7b8a07-2a5d-43d8-9577-a912bbce120d','2026-12-11 17:28:09.662611'),('identity.audit','92151d2c-3091-4ce5-833e-e06c84eba828','2026-12-11 04:00:51.353112'),('identity.audit','9518438a-23b4-46e4-a474-3ba6742faab1','2026-12-11 17:58:54.960977'),('identity.audit','9547b2ad-222f-47f5-83a0-ca89f8a47dbf','2026-12-11 03:40:52.288334'),('identity.audit','95fc0988-d4fc-4910-bd36-e1bf10a2dfa7','2026-12-11 04:31:17.165798'),('identity.audit','96550534-482e-4db7-b450-28deff821641','2026-12-11 17:58:05.122294'),('identity.audit','993d7a63-6f97-465f-a9cf-bc6114e225d6','2026-12-11 06:43:37.338399'),('identity.audit','9d739a7c-f1d3-42dd-b14d-bac2d7976dcf','2026-12-11 06:20:59.435803'),('identity.audit','9dcfd051-9b84-43da-a1bc-c12e754d46aa','2026-12-11 20:26:38.926343'),('identity.audit','a07a47bd-57c7-44ee-8a44-3f0f924a96b2','2026-12-11 06:46:29.458947'),('identity.audit','a1677af0-0e50-42d0-98ed-bbb3d1eb9bcd','2026-12-11 15:42:31.638454'),('identity.audit','a61cc69b-0b6e-459f-ab9a-312d1374b432','2026-12-11 03:34:27.428906'),('identity.audit','a8b3e7c7-b314-4275-b821-c24d2624a4df','2026-12-11 04:33:24.668829'),('identity.audit','a9dcc5ac-207b-499b-89c2-a20f7d2f5dff','2026-12-11 08:16:36.256076'),('identity.audit','ab4a2a32-450e-411b-802d-05e4c640170b','2026-12-11 08:15:11.898617'),('identity.audit','ac725b17-8c5a-4843-bbfb-8763b3126be0','2026-12-11 05:14:08.379828'),('identity.audit','af6c8487-05e2-4f60-8344-cd2cc0b1dcd8','2026-12-11 15:35:58.364934'),('identity.audit','b123ca90-1dde-43ef-bb44-2b949fea3df8','2026-12-11 06:46:28.868045'),('identity.audit','b7ded73d-7328-48f3-8b4d-2d0ee5005d61','2026-12-11 08:33:01.846815'),('identity.audit','bd731010-5faf-4778-bd50-d337b4e11efa','2026-12-11 06:32:34.300567'),('identity.audit','be2f6c51-de4e-4ec2-aa18-6a478880cd1a','2026-12-11 04:30:18.139275'),('identity.audit','beb036d5-e940-4d08-8391-95787cdd8498','2026-12-11 03:43:34.599411'),('identity.audit','c1fe99dc-e4e2-4414-9872-03fbbdc333f9','2026-12-11 17:59:12.311275'),('identity.audit','c3b42a08-2091-4e05-816f-d637c6a7c2d7','2026-12-11 03:58:11.600354'),('identity.audit','c5c497cc-b39a-4370-a122-464c705d6511','2026-12-11 15:55:24.702261'),('identity.audit','c7c9e5a9-9093-4181-94c7-8bf05cedda8a','2026-12-11 15:58:43.665769'),('identity.audit','c8db84da-7e59-435c-9439-432053c1c2dd','2026-12-11 04:20:47.569153'),('identity.audit','cd5e0f1f-6116-410b-b971-c59b386282ed','2026-12-11 03:43:13.798964'),('identity.audit','cf51849f-bf3e-4599-bbe7-ce06a8ae804c','2026-12-11 04:33:13.603492'),('identity.audit','d0b8cfb9-c7eb-4f8c-9329-c8204e27d10d','2026-12-11 04:36:13.173651'),('identity.audit','d1f3359e-9dc1-4b1a-aa9c-6948bccce256','2026-12-11 20:24:17.795257'),('identity.audit','d6c3e433-ddc7-4586-bbe3-49fff47e8f76','2026-12-11 03:56:20.204691'),('identity.audit','d7530447-c8ac-4e24-9703-d1234cb7f825','2026-12-11 03:45:50.217723'),('identity.audit','daf7e7b1-19d1-4238-9d8a-cac39b222376','2026-12-11 07:22:35.407680'),('identity.audit','db9cc33d-d388-4a77-808c-167b3c94aed6','2026-12-11 17:26:55.092918'),('identity.audit','e5923174-3390-4c7e-accf-a6a6e66a6468','2026-12-11 07:41:26.593997'),('identity.audit','e67d5a9c-ba2b-4ebf-8619-57440c2eb0be','2026-12-11 07:56:45.860749'),('identity.audit','e6e07b26-70dd-4e50-8f54-3903b2baca7e','2026-12-11 05:02:03.702324'),('identity.audit','eb924be7-d5e1-4d38-9762-ee290476da34','2026-12-11 04:20:20.509100'),('identity.audit','ee1384ef-68c7-4e35-9a44-798bcfcc987a','2026-12-11 04:39:33.771090'),('identity.audit','f31fd95b-9cdb-4b5f-b527-a6fda918ad64','2026-12-11 15:49:53.291413'),('identity.audit','f42dad80-ce27-4be3-bbd7-56871110593e','2026-12-11 04:02:27.608674'),('identity.audit','f66c33e1-987c-470b-acc6-40e3bac6ed66','2026-12-11 04:30:54.291041'),('identity.audit','f77db87a-f56c-4b4e-9436-6c2fd39e6bc9','2026-12-11 04:26:32.259376'),('identity.audit','f9808d1c-f2cb-420a-8583-70c26ba0c6f5','2026-12-11 07:53:07.393306'),('identity.audit','faa55a1c-b9c3-4159-9a76-5c5e6948b250','2026-12-11 15:37:47.288175'),('identity.audit','fb54ce72-bc1d-4b45-9e8f-79191c5bc334','2026-12-11 03:38:20.015554'),('identity.order-payment-email-notifications','17a628c4-1894-4658-b7a4-b83b2508dc0f','2026-12-11 07:53:19.055870'),('identity.order-payment-email-notifications','259cfb4f-6b5d-4c2e-9217-1f5932e83f46','2026-12-11 03:55:46.383604'),('identity.order-payment-email-notifications','2ca16361-f568-4d12-bb3f-f39b50788322','2026-12-11 08:15:12.417816'),('identity.order-payment-email-notifications','3831311a-172d-41d8-861c-8bac35369237','2026-12-11 20:25:45.031241'),('identity.order-payment-email-notifications','41c4a6b7-13da-476f-9a6d-f8c0bcdf93ed','2026-12-11 04:39:34.486011'),('identity.order-payment-email-notifications','44db5ab8-3fa7-4a9f-a2c0-0666f473418f','2026-12-11 15:44:43.305568'),('identity.order-payment-email-notifications','49b54e03-6608-4c8b-a5d8-d2145a0fd8f4','2026-12-11 07:56:46.544345'),('identity.order-payment-email-notifications','53f5a7d2-07d9-4496-a77f-61aa91fcde3a','2026-12-11 17:46:10.578379'),('identity.order-payment-email-notifications','604786ce-ccb6-44fa-a4ce-bf3311417589','2026-12-11 17:46:09.462299'),('identity.order-payment-email-notifications','6ef9bb2e-e590-4a6c-9a90-941804c6a56b','2026-12-11 06:46:41.060306'),('identity.order-payment-email-notifications','74d106d0-9d2a-4566-a59f-af4d34ac11c4','2026-12-11 04:31:18.883986'),('identity.order-payment-email-notifications','80c69c82-5633-45a0-8410-de0cf370e0a7','2026-12-11 17:46:10.019912'),('identity.order-payment-email-notifications','8cc98b04-1ce9-4559-803b-cb56f340ad6a','2026-12-11 17:46:10.307983'),('identity.order-payment-email-notifications','a0662f75-88c1-4f46-b865-baade2214e27','2026-12-11 17:26:55.921413'),('identity.order-payment-email-notifications','ae1c40e1-6a98-436f-911d-df977cdaa494','2026-12-11 04:02:51.824788'),('identity.order-payment-email-notifications','b1e27ccc-2308-43cd-acf3-954dbdce73c2','2026-12-11 17:58:56.416113'),('identity.order-payment-email-notifications','bc0c203e-b4c2-4d8a-9129-06749d9bc3f9','2026-12-11 04:57:18.691479'),('identity.order-payment-email-notifications','bc5ef0b5-cd5e-42b2-a18a-c7639fd1e51c','2026-12-11 21:39:56.185851'),('identity.order-payment-email-notifications','d0c59dca-dc76-4ad9-ad5e-1eeec5d86d38','2026-12-11 15:58:44.006522'),('identity.order-payment-email-notifications','dcae65c4-ff0d-4799-89c8-e7888a42f5f3','2026-12-11 15:49:53.937439'),('identity.order-payment-email-notifications','ee94b290-7e61-4339-a195-f64b232ae103','2026-12-11 05:00:20.419572'),('identity.order-payment-email-notifications','fc0ac253-7239-440f-b8c5-e649cefc9972','2026-12-11 17:46:09.728263'),('identity.store-email-notifications','2741e047-48f1-4d15-8cb6-f053087cbbf4','2026-12-11 15:35:58.832507'),('identity.store-email-notifications','f74fa0b2-8505-473e-84d0-b28f3c994760','2026-12-11 03:34:39.511494'),('identity.store-status','2741e047-48f1-4d15-8cb6-f053087cbbf4','2026-12-11 15:35:58.342481'),('identity.store-status','679acba0-0645-4bde-8b6b-edcd1c83db3d','2026-12-11 04:14:19.931298'),('identity.store-status','f74fa0b2-8505-473e-84d0-b28f3c994760','2026-12-11 03:34:27.432093');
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
  PRIMARY KEY (`event_id`),
  KEY `idx_outbox_pending` (`published_at`,`next_attempt_at`,`occurred_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `outbox_events`
--

LOCK TABLES `outbox_events` WRITE;
/*!40000 ALTER TABLE `outbox_events` DISABLE KEYS */;
/*!40000 ALTER TABLE `outbox_events` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `store_status_projection`
--

DROP TABLE IF EXISTS `store_status_projection`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `store_status_projection` (
  `store_id` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `aggregate_version` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`store_id`),
  CONSTRAINT `chk_store_status_projection` CHECK ((`status` in (_utf8mb4'APPROVED',_utf8mb4'REJECTED',_utf8mb4'LOCKED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `store_status_projection`
--

LOCK TABLES `store_status_projection` WRITE;
/*!40000 ALTER TABLE `store_status_projection` DISABLE KEYS */;
INSERT INTO `store_status_projection` VALUES (1,3,'APPROVED',2,'2026-12-10 20:34:27.485751'),(2,4,'APPROVED',2,'2026-12-10 21:14:19.940420'),(3,9,'APPROVED',2,'2026-12-11 08:35:58.348348');
/*!40000 ALTER TABLE `store_status_projection` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `role` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `email` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `password_hash` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `full_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `store_id` bigint DEFAULT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `must_change_password` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `token_version` bigint NOT NULL DEFAULT '0',
  `address` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `latitude` decimal(10,8) DEFAULT NULL,
  `longitude` decimal(11,8) DEFAULT NULL,
  `google_sub` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `email` (`email`),
  UNIQUE KEY `uq_users_google_sub` (`google_sub`),
  KEY `idx_users_store_staff_active` (`role`,`store_id`,`deleted_at`),
  CONSTRAINT `chk_users_auth_method` CHECK (((`password_hash` is not null) or (`google_sub` is not null))),
  CONSTRAINT `chk_users_role` CHECK ((`role` in (_utf8mb4'ADMIN',_utf8mb4'STORE_OWNER',_utf8mb4'STORE_STAFF',_utf8mb4'CUSTOMER'))),
  CONSTRAINT `chk_users_staff` CHECK (((`role` = _utf8mb4'STORE_STAFF') = (`store_id` is not null)))
) ENGINE=InnoDB AUTO_INCREMENT=14 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (1,'ADMIN','admin@gmail.com','$2a$10$mJr8KkDMh/D7NIjGxy9efes1cT4JVR4T5vNN6G7l4qRPtbStpwOFq','Administrator','0976732456',NULL,'ACTIVE',0,'2026-12-11 02:42:10',0,NULL,NULL,NULL,NULL,NULL),(2,'STORE_OWNER','owner@gmail.com','$2a$10$c6LX7kU/vSTA973ttDzzhedO8.XAGxvlTWZfACWcqHgWdKXOaAY4C','Chủ cửa hàng mẫu','',NULL,'ACTIVE',0,'2026-12-11 02:42:11',0,NULL,NULL,NULL,NULL,NULL),(3,'STORE_OWNER','viethoang0101010@gmail.com','$2a$10$27ivwugWzNEWtx1UgD6xzuADI6M8JwwjUHxtJGVfsrscnby2.PEyS','Nguyễn  Việt Hoàng','0976732455',NULL,'ACTIVE',0,'2026-12-11 02:57:42',2,NULL,NULL,NULL,'104739171218649295232',NULL),(4,'STORE_OWNER','giathehang@gmail.com','$2a$10$.ZcRHN0P5DeA7F2Rt3YEqO1.6Oe.um.m1TU/PbH/vZxg8QQukGJwu','Nguyễn Thiên Minh','0909190396',NULL,'ACTIVE',0,'2026-12-11 03:45:08',3,'01 Công xã Paris, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh',10.77978500,106.69901800,'113845084960170461783',NULL),(5,'CUSTOMER','vithoang1608@gmail.com',NULL,'0022_Nguyễn Việt Hoàng','0976732455',NULL,'ACTIVE',0,'2026-12-11 03:54:56',0,'532C Xô Viết Nghệ Tĩnh',10.80951568,106.71243958,'113893531617817061581',NULL),(6,'STORE_STAFF','huy@gmail.com','$2a$10$O9KRdzHOfritKWjAPFrbWeyIxNzSLNpqn.GQuaBOhsNyut1haXf12','Nhân Viên Huy','0976732451',1,'ACTIVE',0,'2026-12-11 04:03:33',1,NULL,NULL,NULL,NULL,NULL),(7,'STORE_STAFF','nguyenvana@gmail.com','$2a$10$o3h32IIN.nOMNv1KapkZQOqSNnIJP/iofU9VZy/cNUOWYrO5CYWya','Nguyễn Văn A','0959500396',2,'ACTIVE',0,'2026-12-11 04:37:33',1,NULL,NULL,NULL,NULL,NULL),(8,'CUSTOMER','somethingwentwrong64@gmail.com','$2a$10$g2cU9IhTSjf.2dy7NlYEY.4s07f30Lt.iTwlUt5VEEzkBGYCBCMcG','Trần Nhật Thiên','0912598012',NULL,'ACTIVE',0,'2026-12-11 04:38:33',2,'720A Điện Biên Phủ, Phường 22, Quận Bình Thạnh, TP. Hồ Chí Minh',10.79504600,106.72185300,'104466023791420180307',NULL),(9,'STORE_OWNER','projectqtnew@gmail.com','$2a$10$lfsAU6H/1/OtEQpliqbP3OXda/ZI3f0cUfDRI6tXag6NCVMbb9Jma','Ma Lý Hoàng Ân','0396087467',NULL,'ACTIVE',0,'2026-12-11 15:26:17',1,NULL,NULL,NULL,NULL,NULL),(10,'CUSTOMER','nronamec1909@gmail.com','$2a$10$orU0x77aIAELn7p2p1o1v.cB4vff/DoS47cZgHiMQyqQ7AhxUwDqC','Hoàng Ân','0369987467',NULL,'ACTIVE',0,'2026-12-11 15:41:15',0,NULL,NULL,NULL,NULL,NULL),(11,'STORE_STAFF','aahoanganaa@gmail.com','$2a$10$rTVaMCSfNxfM0af8EZJabOW5ZYfreHDDSelkwESlJmzXkYLw.dU0u','Ma Lý Hoàng Ân','0396087488',3,'ACTIVE',0,'2026-12-11 15:48:37',4,NULL,NULL,NULL,NULL,NULL),(12,'CUSTOMER','bactran2607@gmail.com',NULL,'Bắc Trần',NULL,NULL,'ACTIVE',0,'2026-12-11 17:25:04',0,NULL,NULL,NULL,'103349238877017855232',NULL),(13,'STORE_STAFF','nvon66g4908@gmail.com','$2a$10$dTJDA4kgnlX8WwmqArzFDeEiicl5tbA9gWnYSwUVyA7BPUc03zhgq','nguyen viet hoang','0976732456',1,'ACTIVE',0,'2026-12-11 21:42:57',1,NULL,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-13 13:45:43
