package libreria.dao;

import libreria.util.ConexionBD;
import libreria.util.TestEnv;
import org.junit.jupiter.api.*;
import java.sql.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

/** Comprueba las restricciones reales de MySQL; todas las altas se revierten. */
class IntegridadReferencialTest {
    private Connection con;
    private int tiendaA, tiendaB, clienteA, clienteB, categoriaA, categoriaB, productoA, productoB;
    private String ordenA;

    @BeforeEach void setup() throws Exception {
        for (String[] cfg : new String[][]{{"host","DB_HOST","127.0.0.1"},{"port","DB_PORT","3307"},
                {"user","DB_USER","libaas_app"},{"password","DB_PASSWORD",""}})
            System.setProperty("db."+cfg[0],TestEnv.get(cfg[1],cfg[2]));
        System.setProperty("db.name","libaas_upn_test");
        ConexionBD.recargarConfiguracion();
        con=ConexionBD.getConexion();
        assertThat(con.getCatalog()).isEqualTo("libaas_upn_test");
        con.setAutoCommit(false);
        String uid=UUID.randomUUID().toString().substring(0,8);
        tiendaA=alta("INSERT INTO tenants (slug,nombre,serie) VALUES (?,?,'Q991')","fk-a-"+uid,"Prueba A");
        tiendaB=alta("INSERT INTO tenants (slug,nombre,serie) VALUES (?,?,'Q992')","fk-b-"+uid,"Prueba B");
        clienteA=cliente(tiendaA); clienteB=cliente(tiendaB);
        categoriaA=alta("INSERT INTO categorias (tenant_id,nombre) VALUES (?,'General')",tiendaA);
        categoriaB=alta("INSERT INTO categorias (tenant_id,nombre) VALUES (?,'General')",tiendaB);
        productoA=producto(tiendaA,categoriaA); productoB=producto(tiendaB,categoriaB);
        ordenA="FK-"+uid;
        alta("INSERT INTO pedidos (id,tenant_id,cliente_id) VALUES (?,?,?)",ordenA,tiendaA,clienteA);
    }
    @AfterEach void cleanup() throws Exception {
        try {if(con!=null){con.rollback();con.close();}}
        finally {for(String key:List.of("host","port","name","user","password")) System.clearProperty("db."+key); ConexionBD.recargarConfiguracion();}
    }
    private int alta(String sql,Object... args) throws SQLException {
        try(var ps=con.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            for(int i=0;i<args.length;i++) ps.setObject(i+1,args[i]);
            ps.executeUpdate(); try(var keys=ps.getGeneratedKeys()){return keys.next()?keys.getInt(1):0;}
        }
    }
    private int cliente(int tienda) throws SQLException {
        return alta("INSERT INTO clientes (tenant_id,nombres,apellidos,dni,email,telefono,direccion,password_hash) VALUES (?,'Cliente','Prueba','89000001','fk@example.test','000000000','Ficticia','sin-login')",tienda);
    }
    private int producto(int tienda,int categoria) throws SQLException {
        return alta("INSERT INTO productos (tenant_id,nombre,categoria_id) VALUES (?,'Producto',?)",tienda,categoria);
    }
    private void rechaza(String sql,Object... args) {
        assertThatThrownBy(()->alta(sql,args)).isInstanceOf(SQLException.class)
            .satisfies(e->assertThat(((SQLException)e).getErrorCode()).isEqualTo(1452));
    }
    @Test void categoriaDebePertenecerALaTienda() {rechaza("INSERT INTO productos (tenant_id,nombre,categoria_id) VALUES (?,'Ajeno',?)",tiendaA,categoriaB);}
    @Test void compradorDebePertenecerALaTienda() {rechaza("INSERT INTO pedidos (id,tenant_id,cliente_id) VALUES ('FK-AJENO',?,?)",tiendaA,clienteB);}
    @Test void itemDebeCompartirTiendaConPedidoYProducto() throws Exception {
        String sql="INSERT INTO pedido_items (tenant_id,pedido_id,producto_id,cantidad,precio_unitario) VALUES (?,?,?,1,10)";
        rechaza(sql,tiendaA,ordenA,productoB); rechaza(sql,tiendaB,ordenA,productoB);
        assertThat(alta(sql,tiendaA,ordenA,productoA)).isPositive();
    }
    @Test void preferenciaNoPuedeCambiarDeTienda() {rechaza("INSERT INTO preferencias_accesibilidad (tenant_id,cliente_id) VALUES (?,?)",tiendaA,clienteB);}
    @Test void usoCuponDebeCorresponderAlCompradorDelPedido() throws Exception {
        alta("INSERT INTO codigos_promo (tenant_id,codigo,tipo,valor) VALUES (?,'FK','MONTO_FIJO',1)",tiendaA);
        int otroCliente=alta("INSERT INTO clientes (tenant_id,nombres,apellidos,dni,email,telefono,direccion,password_hash) VALUES (?,'Otro','Cliente','89000002','otro@example.test','000000000','Ficticia','sin-login')",tiendaA);
        rechaza("INSERT INTO codigos_promo_usos (tenant_id,codigo,cliente_id,pedido_id) VALUES (?,'FK',?,?)",tiendaA,otroCliente,ordenA);
        alta("INSERT INTO codigos_promo_usos (tenant_id,codigo,cliente_id,pedido_id) VALUES (?,'FK',?,?)",tiendaA,clienteA,ordenA);
    }
    @Test void administradorDeComprobanteDebePertenecerALaTienda() throws Exception {
        int admin=alta("INSERT INTO administradores (tenant_id,nombre,email,password_hash,codigo_empleado) VALUES (?,'Admin','fk@example.test','sin-login','FK')",tiendaB);
        rechaza("INSERT INTO comprobantes (tenant_id,pedido_id,serie,correlativo,monto,administrador_id) VALUES (?,?,'Q991',1,10,?)",tiendaA,ordenA,admin);
    }
    @Test void correosGlobalesSonUnicosPeroSePuedenRepetirEntreTiendas() throws Exception {
        String email="fk-global-"+UUID.randomUUID()+"@example.test";
        String sql="INSERT INTO administradores (tenant_id,rol,nombre,email,password_hash,codigo_empleado) VALUES (?,'SUPERADMIN','Global',?,'sin-login',?)";
        alta(sql,null,email,"FK-G1");
        assertThatThrownBy(()->alta(sql,null,email,"FK-G2")).isInstanceOf(SQLException.class)
            .satisfies(e->assertThat(((SQLException)e).getErrorCode()).isEqualTo(1062));
        assertThatThrownBy(()->alta(sql,null,"otro-"+email,"FK-G1")).isInstanceOf(SQLException.class)
            .satisfies(e->assertThat(((SQLException)e).getErrorCode()).isEqualTo(1062));
        alta(sql,tiendaA,email,"FK-G1"); alta(sql,tiendaB,email,"FK-G1");
    }
    @Test void auditoriaDebeCorresponderALaTiendaYSuperadminDelPermiso() throws Exception {
        int admin=alta("INSERT INTO administradores (tenant_id,rol,nombre,email,password_hash,codigo_empleado) VALUES (NULL,'SUPERADMIN','Global',?,'sin-login','FK-AUD')","aud-"+UUID.randomUUID()+"@example.test");
        int permiso=alta("INSERT INTO permisos_soporte (tenant_id,superadmin_id,fecha_inicio,fecha_fin) VALUES (?,?,NOW(),DATE_ADD(NOW(),INTERVAL 1 HOUR))",tiendaA,admin);
        String sql="INSERT INTO auditoria_soporte (tenant_id,permiso_soporte_id,superadmin_id,accion) VALUES (?,?,?,'PRUEBA')";
        rechaza(sql,tiendaB,permiso,admin); alta(sql,tiendaA,permiso,admin);
    }
    @Test void vistasUsanPermisosDelInvocador() throws Exception {
        try(var ps=con.prepareStatement("SELECT SECURITY_TYPE FROM information_schema.views WHERE table_schema=DATABASE()" );var rs=ps.executeQuery()) {
            int cantidad=0; while(rs.next()){assertThat(rs.getString(1)).isEqualTo("INVOKER");cantidad++;} assertThat(cantidad).isEqualTo(3);
        }
    }
}
