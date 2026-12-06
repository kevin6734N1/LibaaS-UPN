-- ============================================================================
-- LibaaS-UPN — dump de demostración (estructura + datos genéricos)
-- ============================================================================
-- 15 tablas y 3 vistas del prototipo multi-tenant, con dos librerías de ejemplo
-- (/demo-a/ y /demo-b/), cuentas ficticias con dominio @demo.test y datos sin
-- relación con personas o negocios reales.
--
-- Todas las cuentas de demostración usan la contraseña pública: DemoLibaaS2026!
--
-- Importar sobre una base vacía de MySQL 8.4:
--   mysql -u root -p libaas_upn < database/libaas_upn.sql
-- ============================================================================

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
DROP TABLE IF EXISTS `administradores`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `administradores` (
  `id` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `email` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `password_hash` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `codigo_empleado` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `fecha_registro` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` int DEFAULT NULL,
  `rol` enum('SUPERADMIN','ADMIN','VENDEDOR') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ADMIN',
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `email_global` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci GENERATED ALWAYS AS ((case when (`tenant_id` is null) then `email` else NULL end)) VIRTUAL,
  `codigo_global` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci GENERATED ALWAYS AS ((case when (`tenant_id` is null) then `codigo_empleado` else NULL end)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_admin_tenant_email` (`tenant_id`,`email`),
  UNIQUE KEY `uq_admin_tenant_codigo` (`tenant_id`,`codigo_empleado`),
  UNIQUE KEY `uq_admin_tenant_id` (`tenant_id`,`id`),
  UNIQUE KEY `uq_admin_email_global` (`email_global`),
  UNIQUE KEY `uq_admin_codigo_global` (`codigo_global`),
  CONSTRAINT `fk_admin_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `administradores` WRITE;
/*!40000 ALTER TABLE `administradores` DISABLE KEYS */;
INSERT INTO `administradores` (`id`, `nombre`, `email`, `password_hash`, `codigo_empleado`, `fecha_registro`, `tenant_id`, `rol`, `activo`) VALUES (1,'Superadmin de demostración','superadmin@demo.test','$2a$10$K8luUFDlxd02eLs6o6DQbO.yKDwTFwCzBZs3bCrn23cjOcXxqgoxy','SA-001',NOW(),NULL,'SUPERADMIN',1),(11,'Admin Horizonte','admin@demo-a.test','$2a$10$K8luUFDlxd02eLs6o6DQbO.yKDwTFwCzBZs3bCrn23cjOcXxqgoxy','ADM-001',NOW(),1,'ADMIN',1),(12,'Admin Aurora','admin@demo-b.test','$2a$10$K8luUFDlxd02eLs6o6DQbO.yKDwTFwCzBZs3bCrn23cjOcXxqgoxy','ADM-001',NOW(),2,'ADMIN',1),(21,'Vendedor Horizonte','vendedor@demo-a.test','$2a$10$K8luUFDlxd02eLs6o6DQbO.yKDwTFwCzBZs3bCrn23cjOcXxqgoxy','VEN-001',NOW(),1,'VENDEDOR',1),(22,'Vendedor Aurora','vendedor@demo-b.test','$2a$10$K8luUFDlxd02eLs6o6DQbO.yKDwTFwCzBZs3bCrn23cjOcXxqgoxy','VEN-001',NOW(),2,'VENDEDOR',1);
/*!40000 ALTER TABLE `administradores` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `auditoria_soporte`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `auditoria_soporte` (
  `id` int NOT NULL AUTO_INCREMENT,
  `permiso_soporte_id` int DEFAULT NULL,
  `tenant_id` int NOT NULL,
  `superadmin_id` int NOT NULL,
  `accion` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `detalle` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `fecha` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_auditoria_tenant` (`tenant_id`),
  KEY `idx_auditoria_superadmin` (`superadmin_id`),
  KEY `fk_auditoria_permiso` (`permiso_soporte_id`),
  KEY `fk_auditoria_permiso_tenant_admin` (`tenant_id`,`permiso_soporte_id`,`superadmin_id`),
  CONSTRAINT `fk_auditoria_permiso_tenant_admin` FOREIGN KEY (`tenant_id`, `permiso_soporte_id`, `superadmin_id`) REFERENCES `permisos_soporte` (`tenant_id`, `id`, `superadmin_id`),
  CONSTRAINT `fk_auditoria_superadmin` FOREIGN KEY (`superadmin_id`) REFERENCES `administradores` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_auditoria_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `auditoria_soporte` WRITE;
/*!40000 ALTER TABLE `auditoria_soporte` DISABLE KEYS */;
/*!40000 ALTER TABLE `auditoria_soporte` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `categorias`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `categorias` (
  `id` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `icono` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` int NOT NULL DEFAULT '1',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_categoria_tenant_nombre` (`tenant_id`,`nombre`),
  UNIQUE KEY `uq_categoria_tenant_id` (`tenant_id`,`id`),
  CONSTRAINT `fk_categoria_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `categorias` WRITE;
/*!40000 ALTER TABLE `categorias` DISABLE KEYS */;
INSERT INTO `categorias` VALUES (11,'Libros','images/libro-logo.png',1),(12,'Libros','images/libro-logo.png',2);
/*!40000 ALTER TABLE `categorias` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `clientes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clientes` (
  `id` int NOT NULL AUTO_INCREMENT,
  `nombres` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `apellidos` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `dni` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `email` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `telefono` varchar(15) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `direccion` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `password_hash` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `fecha_registro` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` int NOT NULL DEFAULT '1',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_cliente_tenant_email` (`tenant_id`,`email`),
  UNIQUE KEY `uq_cliente_tenant_dni` (`tenant_id`,`dni`),
  UNIQUE KEY `uq_cliente_tenant_id` (`tenant_id`,`id`),
  KEY `idx_email` (`email`),
  KEY `idx_dni` (`dni`),
  CONSTRAINT `fk_cliente_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `clientes` WRITE;
/*!40000 ALTER TABLE `clientes` DISABLE KEYS */;
INSERT INTO `clientes` VALUES (11,'Cliente','Demo A','80000001','cliente@demo.test','000000011','Dirección ficticia','$2a$10$K8luUFDlxd02eLs6o6DQbO.yKDwTFwCzBZs3bCrn23cjOcXxqgoxy',1,NOW(),1),(12,'Cliente','Demo B','80000001','cliente@demo.test','000000012','Dirección ficticia','$2a$10$K8luUFDlxd02eLs6o6DQbO.yKDwTFwCzBZs3bCrn23cjOcXxqgoxy',1,NOW(),2);
/*!40000 ALTER TABLE `clientes` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `codigos_promo`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `codigos_promo` (
  `codigo` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `tipo` enum('PORCENTAJE','MONTO_FIJO') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `valor` decimal(10,2) NOT NULL,
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `fecha_expiracion` date DEFAULT NULL,
  `fecha_creacion` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` int NOT NULL DEFAULT '1',
  PRIMARY KEY (`tenant_id`,`codigo`),
  CONSTRAINT `fk_promo_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_promo_valor` CHECK (((`valor` > 0) and ((`tipo` <> _utf8mb4'PORCENTAJE') or (`valor` <= 100))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `codigos_promo` WRITE;
/*!40000 ALTER TABLE `codigos_promo` DISABLE KEYS */;
INSERT INTO `codigos_promo` VALUES ('DEMO5','MONTO_FIJO',5.00,1,NULL,NOW(),1),('DEMO5','MONTO_FIJO',5.00,1,NULL,NOW(),2);
/*!40000 ALTER TABLE `codigos_promo` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `codigos_promo_usos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `codigos_promo_usos` (
  `codigo` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `cliente_id` int NOT NULL,
  `pedido_id` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `fecha_uso` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` int NOT NULL DEFAULT '1',
  PRIMARY KEY (`tenant_id`,`codigo`,`cliente_id`),
  KEY `fk_promo_uso_cliente` (`cliente_id`),
  KEY `idx_promo_uso_pedido` (`tenant_id`,`pedido_id`),
  KEY `fk_promo_uso_pedido` (`pedido_id`),
  KEY `fk_promo_uso_cliente_tenant` (`tenant_id`,`cliente_id`),
  KEY `fk_promo_uso_pedido_cliente` (`tenant_id`,`pedido_id`,`cliente_id`),
  CONSTRAINT `fk_promo_uso_cliente_tenant` FOREIGN KEY (`tenant_id`, `cliente_id`) REFERENCES `clientes` (`tenant_id`, `id`) ON DELETE CASCADE,
  CONSTRAINT `fk_promo_uso_codigo` FOREIGN KEY (`tenant_id`, `codigo`) REFERENCES `codigos_promo` (`tenant_id`, `codigo`) ON DELETE CASCADE,
  CONSTRAINT `fk_promo_uso_pedido_cliente` FOREIGN KEY (`tenant_id`, `pedido_id`, `cliente_id`) REFERENCES `pedidos` (`tenant_id`, `id`, `cliente_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_promo_uso_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `codigos_promo_usos` WRITE;
/*!40000 ALTER TABLE `codigos_promo_usos` DISABLE KEYS */;
/*!40000 ALTER TABLE `codigos_promo_usos` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `comprobantes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `comprobantes` (
  `id` int NOT NULL AUTO_INCREMENT,
  `pedido_id` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `tipo_comprobante` enum('BOLETA','FACTURA') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'BOLETA',
  `serie` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'B001',
  `monto` decimal(10,2) NOT NULL,
  `administrador_id` int DEFAULT NULL,
  `fecha_emision` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` int NOT NULL DEFAULT '1',
  `correlativo` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_comprobante_pedido` (`pedido_id`),
  UNIQUE KEY `uq_comprobante_tenant_serie_correlativo` (`tenant_id`,`serie`,`correlativo`),
  KEY `fk_comprobante_admin` (`administrador_id`),
  KEY `fk_comprobante_pedido_tenant` (`tenant_id`,`pedido_id`),
  KEY `fk_comprobante_admin_tenant` (`tenant_id`,`administrador_id`),
  CONSTRAINT `fk_comprobante_admin_tenant` FOREIGN KEY (`tenant_id`, `administrador_id`) REFERENCES `administradores` (`tenant_id`, `id`),
  CONSTRAINT `fk_comprobante_pedido_tenant` FOREIGN KEY (`tenant_id`, `pedido_id`) REFERENCES `pedidos` (`tenant_id`, `id`) ON DELETE CASCADE,
  CONSTRAINT `fk_comprobante_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `comprobantes` WRITE;
/*!40000 ALTER TABLE `comprobantes` DISABLE KEYS */;
INSERT INTO `comprobantes` VALUES (1,'PED-DEMO-A-001','BOLETA','A001',25.00,11,NOW(),1,1),(2,'PED-DEMO-B-001','BOLETA','B001',20.00,12,NOW(),2,1);
/*!40000 ALTER TABLE `comprobantes` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pedido_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pedido_items` (
  `id` int NOT NULL AUTO_INCREMENT,
  `pedido_id` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `producto_id` int NOT NULL,
  `cantidad` int NOT NULL DEFAULT '1',
  `precio_unitario` decimal(10,2) NOT NULL,
  `producto_nombre` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` int NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_item_producto` (`producto_id`),
  KEY `idx_pedido` (`pedido_id`),
  KEY `fk_item_pedido_tenant` (`tenant_id`,`pedido_id`),
  KEY `fk_item_producto_tenant` (`tenant_id`,`producto_id`),
  CONSTRAINT `fk_item_pedido_tenant` FOREIGN KEY (`tenant_id`, `pedido_id`) REFERENCES `pedidos` (`tenant_id`, `id`) ON DELETE CASCADE,
  CONSTRAINT `fk_item_producto_tenant` FOREIGN KEY (`tenant_id`, `producto_id`) REFERENCES `productos` (`tenant_id`, `id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pedido_items` WRITE;
/*!40000 ALTER TABLE `pedido_items` DISABLE KEYS */;
INSERT INTO `pedido_items` VALUES (1,'PED-DEMO-A-001',101,1,25.00,'Pack de libros de muestra',1),(2,'PED-DEMO-B-001',201,1,20.00,'Pack de libros de muestra Aurora',2);
/*!40000 ALTER TABLE `pedido_items` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `pedidos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `pedidos` (
  `id` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `cliente_id` int NOT NULL,
  `fecha` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `estado` enum('PENDIENTE','CONFIRMADO','ENVIADO','ENTREGADO','CANCELADO') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDIENTE',
  `subtotal` decimal(10,2) NOT NULL DEFAULT '0.00',
  `descuento` decimal(10,2) NOT NULL DEFAULT '0.00',
  `envio` decimal(10,2) NOT NULL DEFAULT '0.00',
  `total` decimal(10,2) NOT NULL DEFAULT '0.00',
  `direccion_entrega` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `metodo_pago` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` int NOT NULL DEFAULT '1',
  `tipo_entrega` enum('DELIVERY','RECOJO') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'RECOJO',
  `codigo_promo` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `descuento_promo` decimal(10,2) NOT NULL DEFAULT '0.00',
  `solicitud_id` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `solicitud_hash` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tienda_nombre` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tienda_direccion` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tienda_telefono` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tienda_email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `cliente_email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_pedido_tenant_id` (`tenant_id`,`id`),
  UNIQUE KEY `uq_pedido_tenant_cliente` (`tenant_id`,`id`,`cliente_id`),
  UNIQUE KEY `uq_pedido_solicitud` (`tenant_id`,`cliente_id`,`solicitud_id`),
  KEY `idx_cliente` (`cliente_id`),
  KEY `idx_estado` (`estado`),
  KEY `idx_fecha` (`fecha`),
  CONSTRAINT `fk_pedido_cliente_tenant` FOREIGN KEY (`tenant_id`, `cliente_id`) REFERENCES `clientes` (`tenant_id`, `id`),
  CONSTRAINT `fk_pedido_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `pedidos` WRITE;
/*!40000 ALTER TABLE `pedidos` DISABLE KEYS */;
INSERT INTO `pedidos` VALUES ('PED-DEMO-A-001',11,NOW(),'CONFIRMADO',25.00,0.00,0.00,25.00,NULL,'SIMULADO',1,'RECOJO',NULL,0.00,NULL,NULL,'Librería Horizonte','Dirección ficticia A','000000001','contacto@demo-a.test','cliente@demo.test'),('PED-DEMO-B-001',12,NOW(),'CONFIRMADO',20.00,0.00,0.00,20.00,NULL,'SIMULADO',2,'RECOJO',NULL,0.00,NULL,NULL,'Librería Aurora','Dirección ficticia B','000000002','contacto@demo-b.test','cliente@demo.test');
/*!40000 ALTER TABLE `pedidos` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `permisos_soporte`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `permisos_soporte` (
  `id` int NOT NULL AUTO_INCREMENT,
  `tenant_id` int NOT NULL,
  `superadmin_id` int NOT NULL,
  `fecha_inicio` datetime NOT NULL,
  `fecha_fin` datetime NOT NULL,
  `alcance` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DIAGNOSTICO_LECTURA',
  `revocado_at` datetime DEFAULT NULL,
  `motivo` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_permiso_tenant_admin` (`tenant_id`,`id`,`superadmin_id`),
  KEY `idx_permiso_tenant_superadmin` (`tenant_id`,`superadmin_id`),
  KEY `idx_permiso_vigencia` (`fecha_fin`,`revocado_at`),
  KEY `fk_permiso_superadmin` (`superadmin_id`),
  CONSTRAINT `fk_permiso_superadmin` FOREIGN KEY (`superadmin_id`) REFERENCES `administradores` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_permiso_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `permisos_soporte` WRITE;
/*!40000 ALTER TABLE `permisos_soporte` DISABLE KEYS */;
/*!40000 ALTER TABLE `permisos_soporte` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `preferencias_accesibilidad`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `preferencias_accesibilidad` (
  `cliente_id` int NOT NULL,
  `tipo_daltonismo` enum('ninguno','protanopia','deuteranopia','tritanopia') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ninguno',
  `lectura_voz_activa` tinyint(1) NOT NULL DEFAULT '0',
  `fecha_actualizacion` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `tenant_id` int NOT NULL DEFAULT '1',
  PRIMARY KEY (`cliente_id`),
  KEY `fk_pref_cliente_tenant` (`tenant_id`,`cliente_id`),
  CONSTRAINT `fk_pref_cliente_tenant` FOREIGN KEY (`tenant_id`, `cliente_id`) REFERENCES `clientes` (`tenant_id`, `id`) ON DELETE CASCADE,
  CONSTRAINT `fk_pref_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `preferencias_accesibilidad` WRITE;
/*!40000 ALTER TABLE `preferencias_accesibilidad` DISABLE KEYS */;
INSERT INTO `preferencias_accesibilidad` VALUES (11,'ninguno',0,NOW(),1),(12,'ninguno',0,NOW(),2);
/*!40000 ALTER TABLE `preferencias_accesibilidad` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `productos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `productos` (
  `id` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `descripcion` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `precio` decimal(10,2) NOT NULL DEFAULT '0.00',
  `stock` int NOT NULL DEFAULT '0',
  `categoria_id` int NOT NULL,
  `imagen` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'images/productos.png',
  `etiqueta` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `fecha_creacion` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `tenant_id` int NOT NULL DEFAULT '1',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_producto_tenant_id` (`tenant_id`,`id`),
  KEY `idx_categoria` (`categoria_id`),
  KEY `idx_activo` (`activo`),
  KEY `fk_producto_categoria_tenant` (`tenant_id`,`categoria_id`),
  CONSTRAINT `fk_producto_categoria_tenant` FOREIGN KEY (`tenant_id`, `categoria_id`) REFERENCES `categorias` (`tenant_id`, `id`),
  CONSTRAINT `fk_producto_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=203 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `productos` WRITE;
/*!40000 ALTER TABLE `productos` DISABLE KEYS */;
INSERT INTO `productos` VALUES (101,'Pack de libros de muestra','Producto ficticio',25.00,29,11,'images/productos/pack-libros.png','NUEVO',1,NOW(),1),(102,'Libro de muestra Horizonte','Producto ficticio',15.00,30,11,'images/productos/pack-libros.png',NULL,1,NOW(),1),(201,'Pack de libros de muestra Aurora','Producto ficticio',20.00,29,12,'images/productos/pack-libros.png','NUEVO',1,NOW(),2),(202,'Libro de muestra Aurora','Producto ficticio',10.00,30,12,'images/productos/pack-libros.png',NULL,1,NOW(),2);
/*!40000 ALTER TABLE `productos` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `purgas_archivos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `purgas_archivos` (
  `tenant_id` int NOT NULL,
  `fecha` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `purgas_archivos` WRITE;
/*!40000 ALTER TABLE `purgas_archivos` DISABLE KEYS */;
/*!40000 ALTER TABLE `purgas_archivos` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `series_historial`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `series_historial` (
  `serie` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `fecha_alta` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`serie`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `series_historial` WRITE;
/*!40000 ALTER TABLE `series_historial` DISABLE KEYS */;
INSERT INTO `series_historial` VALUES ('A001',NOW()),('B001',NOW());
/*!40000 ALTER TABLE `series_historial` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `tenants`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenants` (
  `id` int NOT NULL AUTO_INCREMENT,
  `slug` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `nombre` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `direccion` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `telefono` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `email_contacto` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `logo_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `color_primario` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '#0d6efd',
  `color_secundario` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '#6c757d',
  `delivery_activo` tinyint(1) NOT NULL DEFAULT '0',
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `plan` enum('BASICO','PLUS','MAX') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'BASICO',
  `serie` varchar(4) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `ultimo_correlativo` int NOT NULL DEFAULT '0',
  `fecha_creacion` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `cupones_activos` tinyint(1) NOT NULL DEFAULT '0',
  `fecha_vencimiento_plan` datetime DEFAULT NULL,
  `estado_suscripcion` enum('VIGENTE','VENCIDA') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'VIGENTE',
  `fecha_cierre_programado` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_tenant_slug` (`slug`),
  UNIQUE KEY `uq_tenant_serie` (`serie`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `tenants` WRITE;
/*!40000 ALTER TABLE `tenants` DISABLE KEYS */;
INSERT INTO `tenants` VALUES (1,'demo-a','Librería Horizonte','Dirección ficticia A','000000001','contacto@demo-a.test',NULL,'#1259C3','#6c757d',1,1,'PLUS','A001',1,NOW(),1,DATE_ADD(NOW(), INTERVAL 30 DAY),'VIGENTE',NULL),(2,'demo-b','Librería Aurora','Dirección ficticia B','000000002','contacto@demo-b.test',NULL,'#6d28d9','#6c757d',0,1,'BASICO','B001',1,NOW(),1,DATE_ADD(NOW(), INTERVAL 30 DAY),'VIGENTE',NULL);
/*!40000 ALTER TABLE `tenants` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `vista_clientes_resumen`;
/*!50001 DROP VIEW IF EXISTS `vista_clientes_resumen`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `vista_clientes_resumen` AS SELECT 
 1 AS `tenant_id`,
 1 AS `id`,
 1 AS `nombres`,
 1 AS `apellidos`,
 1 AS `dni`,
 1 AS `email`,
 1 AS `telefono`,
 1 AS `direccion`,
 1 AS `activo`,
 1 AS `fecha_registro`,
 1 AS `total_pedidos`,
 1 AS `total_gastado`*/;
SET character_set_client = @saved_cs_client;
DROP TABLE IF EXISTS `vista_top_productos`;
/*!50001 DROP VIEW IF EXISTS `vista_top_productos`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `vista_top_productos` AS SELECT 
 1 AS `tenant_id`,
 1 AS `id`,
 1 AS `nombre`,
 1 AS `unidades_vendidas`,
 1 AS `ingresos_generados`*/;
SET character_set_client = @saved_cs_client;
DROP TABLE IF EXISTS `vista_ventas_categoria`;
/*!50001 DROP VIEW IF EXISTS `vista_ventas_categoria`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `vista_ventas_categoria` AS SELECT 
 1 AS `tenant_id`,
 1 AS `id`,
 1 AS `categoria`,
 1 AS `ingresos`*/;
SET character_set_client = @saved_cs_client;
/*!50001 DROP VIEW IF EXISTS `vista_clientes_resumen`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_unicode_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 SQL SECURITY INVOKER */
/*!50001 VIEW `vista_clientes_resumen` AS select `c`.`tenant_id` AS `tenant_id`,`c`.`id` AS `id`,`c`.`nombres` AS `nombres`,`c`.`apellidos` AS `apellidos`,`c`.`dni` AS `dni`,`c`.`email` AS `email`,`c`.`telefono` AS `telefono`,`c`.`direccion` AS `direccion`,`c`.`activo` AS `activo`,`c`.`fecha_registro` AS `fecha_registro`,count(distinct `p`.`id`) AS `total_pedidos`,coalesce(sum((case when (`co`.`pedido_id` is not null) then `p`.`total` else 0 end)),0) AS `total_gastado` from ((`clientes` `c` left join `pedidos` `p` on(((`p`.`tenant_id` = `c`.`tenant_id`) and (`p`.`cliente_id` = `c`.`id`)))) left join `comprobantes` `co` on(((`co`.`tenant_id` = `p`.`tenant_id`) and (`co`.`pedido_id` = `p`.`id`)))) group by `c`.`tenant_id`,`c`.`id` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!50001 DROP VIEW IF EXISTS `vista_top_productos`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_unicode_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 SQL SECURITY INVOKER */
/*!50001 VIEW `vista_top_productos` AS select `pr`.`tenant_id` AS `tenant_id`,`pr`.`id` AS `id`,`pr`.`nombre` AS `nombre`,sum(`pi`.`cantidad`) AS `unidades_vendidas`,sum((`pi`.`cantidad` * `pi`.`precio_unitario`)) AS `ingresos_generados` from ((`pedido_items` `pi` join `productos` `pr` on(((`pr`.`tenant_id` = `pi`.`tenant_id`) and (`pr`.`id` = `pi`.`producto_id`)))) join `comprobantes` `co` on(((`co`.`tenant_id` = `pi`.`tenant_id`) and (`co`.`pedido_id` = `pi`.`pedido_id`)))) group by `pr`.`tenant_id`,`pr`.`id` order by `unidades_vendidas` desc */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!50001 DROP VIEW IF EXISTS `vista_ventas_categoria`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_unicode_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 SQL SECURITY INVOKER */
/*!50001 VIEW `vista_ventas_categoria` AS select `cat`.`tenant_id` AS `tenant_id`,`cat`.`id` AS `id`,`cat`.`nombre` AS `categoria`,sum((`pi`.`cantidad` * `pi`.`precio_unitario`)) AS `ingresos` from (((`pedido_items` `pi` join `productos` `pr` on(((`pr`.`tenant_id` = `pi`.`tenant_id`) and (`pr`.`id` = `pi`.`producto_id`)))) join `categorias` `cat` on(((`cat`.`tenant_id` = `pr`.`tenant_id`) and (`cat`.`id` = `pr`.`categoria_id`)))) join `comprobantes` `co` on(((`co`.`tenant_id` = `pi`.`tenant_id`) and (`co`.`pedido_id` = `pi`.`pedido_id`)))) group by `cat`.`tenant_id`,`cat`.`id` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

