-- LibaaS multi-tenant: estructura actual, sin datos personales ni credenciales.
-- Importar en una base VACÍA de MySQL 8.4. No desactiva las claves foráneas.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET FOREIGN_KEY_CHECKS=1;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `series_historial` (
  `serie` varchar(4) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fecha_alta` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`serie`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
  `email_global` varchar(120) COLLATE utf8mb4_unicode_ci GENERATED ALWAYS AS ((case when (`tenant_id` is null) then `email` else NULL end)) VIRTUAL,
  `codigo_global` varchar(20) COLLATE utf8mb4_unicode_ci GENERATED ALWAYS AS ((case when (`tenant_id` is null) then `codigo_empleado` else NULL end)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_admin_tenant_email` (`tenant_id`,`email`),
  UNIQUE KEY `uq_admin_tenant_codigo` (`tenant_id`,`codigo_empleado`),
  UNIQUE KEY `uq_admin_tenant_id` (`tenant_id`,`id`),
  UNIQUE KEY `uq_admin_email_global` (`email_global`),
  UNIQUE KEY `uq_admin_codigo_global` (`codigo_global`),
  CONSTRAINT `fk_admin_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `categorias` (
  `id` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `icono` varchar(120) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tenant_id` int NOT NULL DEFAULT '1',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_categoria_tenant_nombre` (`tenant_id`,`nombre`),
  UNIQUE KEY `uq_categoria_tenant_id` (`tenant_id`,`id`),
  CONSTRAINT `fk_categoria_tenant` FOREIGN KEY (`tenant_id`) REFERENCES `tenants` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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

CREATE TABLE `purgas_archivos` (
  `tenant_id` int NOT NULL,
  `fecha` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW vista_clientes_resumen AS
SELECT c.tenant_id,c.id,c.nombres,c.apellidos,c.dni,c.email,c.telefono,c.direccion,c.activo,c.fecha_registro,
 COUNT(DISTINCT p.id) AS total_pedidos,
 COALESCE(SUM(CASE WHEN co.pedido_id IS NOT NULL THEN p.total ELSE 0 END),0) AS total_gastado
FROM clientes c LEFT JOIN pedidos p ON p.tenant_id=c.tenant_id AND p.cliente_id=c.id
 LEFT JOIN comprobantes co ON co.tenant_id=p.tenant_id AND co.pedido_id=p.id
GROUP BY c.tenant_id,c.id;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW vista_top_productos AS
SELECT pr.tenant_id,pr.id,pr.nombre,SUM(pi.cantidad) AS unidades_vendidas,
 SUM(pi.cantidad*pi.precio_unitario) AS ingresos_generados
FROM pedido_items pi JOIN productos pr ON pr.tenant_id=pi.tenant_id AND pr.id=pi.producto_id
 JOIN comprobantes co ON co.tenant_id=pi.tenant_id AND co.pedido_id=pi.pedido_id
GROUP BY pr.tenant_id,pr.id ORDER BY unidades_vendidas DESC;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW vista_ventas_categoria AS
SELECT cat.tenant_id,cat.id,cat.nombre AS categoria,SUM(pi.cantidad*pi.precio_unitario) AS ingresos
FROM pedido_items pi JOIN productos pr ON pr.tenant_id=pi.tenant_id AND pr.id=pi.producto_id
 JOIN categorias cat ON cat.tenant_id=pr.tenant_id AND cat.id=pr.categoria_id
 JOIN comprobantes co ON co.tenant_id=pi.tenant_id AND co.pedido_id=pi.pedido_id
GROUP BY cat.tenant_id,cat.id;

