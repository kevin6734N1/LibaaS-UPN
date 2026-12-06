package libreria.dao;

import libreria.util.*;
import org.junit.jupiter.api.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

/** Actual MySQL, only disposable test-schema fixtures are changed. */
class PlataformaDAOTest {
    PlataformaDAO dao=new PlataformaDAO();
    List<Integer> ids=new ArrayList<>(); int admin; int first; int second; String key;
    LocalDate from=LocalDate.of(2035,1,1), to=LocalDate.of(2035,2,1);
    @BeforeEach void setup() throws Exception {
        for(String field:List.of("host","port","user","password")) System.setProperty("db."+field,TestEnv.get("DB_"+field.toUpperCase(),field.equals("host")?"127.0.0.1":field.equals("port")?"3307":field.equals("user")?"libaas_app":""));
        System.setProperty("db.name","libaas_upn_test");ConexionBD.recargarConfiguracion();key=UUID.randomUUID().toString().substring(0,8);
        try(var con=ConexionBD.getConexion()) {
            assertThat(con.getCatalog()).isEqualTo("libaas_upn_test");
            first=tenant(con,"Activa "+key,"P101",true);second=tenant(con,"Inactiva "+key,"P102",false);
            admin=insert(con,"INSERT INTO administradores(nombre,email,password_hash,codigo_empleado,rol,tenant_id) VALUES (?,?,?,?,'SUPERADMIN',NULL)","Platform test",key+"@platform.test","hash","PL-"+key);
            int c1=client(con,first),c2=client(con,second);
            order(con,first,c1,"1","CONFIRMADO",50,true,"2035-01-10");
            order(con,first,c1,"2","CONFIRMADO",70,false,"2035-01-10");
            order(con,first,c1,"3","CANCELADO",90,true,"2035-01-10");
            order(con,second,c2,"4","ENVIADO",125,true,"2035-01-11");
            order(con,second,c2,"5","PENDIENTE",20,false,"2035-01-11");
            order(con,first,c1,"6","ENTREGADO",99,true,"2034-12-31");
            execute(con,"INSERT INTO permisos_soporte(tenant_id,superadmin_id,fecha_inicio,fecha_fin,alcance,motivo) VALUES (?,?,NOW(),DATE_ADD(NOW(),INTERVAL 1 HOUR),'LECTURA','Fixture')",first,admin);
        }
    }
    int tenant(Connection con,String name,String serie,boolean active) throws SQLException {
        int id=insert(con,"INSERT INTO tenants(nombre,slug,serie,activo,plan,fecha_vencimiento_plan,fecha_cierre_programado) VALUES (?,?,?,?, 'PLUS','2035-12-01','2000-01-01')",name,"pl-"+name.toLowerCase().split(" ")[0]+"-"+key,serie,active);ids.add(id);return id;
    }
    int client(Connection con,int tenant) throws SQLException {
        return insert(con,"INSERT INTO clientes(tenant_id,nombres,apellidos,dni,email,password_hash,telefono,direccion) VALUES (?, 'Prueba','Privada','80123456','privado@platform.test','hash','999999999','Prueba')",tenant);
    }
    void order(Connection con,int tenant,int client,String suffix,String state,double total,boolean receipt,String date) throws SQLException {
        String id="PL-"+key+"-"+suffix;
        execute(con,"INSERT INTO pedidos(id,tenant_id,cliente_id,fecha,estado,total) VALUES (?,?,?,?,?,?)",id,tenant,client,date,state,total);
        if(receipt)execute(con,"INSERT INTO comprobantes(pedido_id,tenant_id,monto,serie,correlativo) VALUES (?,?,?,'P101',?)",id,tenant,total,Integer.parseInt(suffix));
    }
    int insert(Connection con,String sql,Object... params) throws SQLException {
        try(var ps=con.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {for(int i=0;i<params.length;i++)ps.setObject(i+1,params[i]);ps.executeUpdate();try(var rs=ps.getGeneratedKeys()){rs.next();return rs.getInt(1);}}
    }
    void execute(Connection con,String sql,Object... params) throws SQLException {try(var ps=con.prepareStatement(sql)){for(int i=0;i<params.length;i++)ps.setObject(i+1,params[i]);ps.executeUpdate();}}
    @AfterEach void cleanup() throws Exception {
        try(var con=ConexionBD.getConexion()) {
            assertThat(con.getCatalog()).isEqualTo("libaas_upn_test");
            for(int id:ids) {
                for(String table:List.of("permisos_soporte","comprobantes","pedidos","clientes"))execute(con,"DELETE FROM "+table+" WHERE tenant_id=?",id);
                execute(con,"DELETE FROM tenants WHERE id=?",id);
            }
            if(admin>0)execute(con,"DELETE FROM administradores WHERE id=? AND tenant_id IS NULL",admin);
        } finally {for(String key:List.of("db.host","db.port","db.name","db.user","db.password"))System.clearProperty(key);ConexionBD.recargarConfiguracion();}
    }
    @SuppressWarnings("unchecked")
    @Test void graficasYTarjetasCoincidenIncluyenHistorialInactivoYExcluyenCancelados() throws Exception {
        var report=dao.reporte(from,to);var stats=(Map<?,?>)report.get("stats");
        assertThat(((Number)stats.get("ingresos")).doubleValue()).isEqualTo(175);
        assertThat(((Number)stats.get("ventas")).intValue()).isEqualTo(2);
        assertThat(((Number)stats.get("pedidos")).intValue()).isEqualTo(5);
        var days=(List<Map<String,Object>>)report.get("ventasPorDia");
        assertThat(days.stream().mapToDouble(row->((Number)row.get("valor")).doubleValue()).sum()).isEqualTo(175);
        assertThat(Json.escribir(report)).doesNotContain("privado@platform.test","Privada","PL-"+key);
    }
    @Test void desactivarConservaDatosCancelaPurgaYRevocaSoporte() throws Exception {
        dao.cambiarEstado(first,false,"Activa "+key);
        var tenant=new TenantDAO().buscarPorId(first);assertThat(tenant.isActivo()).isFalse();assertThat(tenant.getFechaCierreProgramado()).isNull();
        assertThat(new TenantCleanup().purge(first)).isFalse();
        assertThat(new SoporteDAO().obtenerPermisoActivo(first,admin)).isNull();
        assertThat(((Number)((Map<?,?>)dao.reporte(from,to).get("stats")).get("ingresos")).doubleValue()).isEqualTo(175);
        try(var con=ConexionBD.getConexion();var ps=con.prepareStatement("SELECT COUNT(*) FROM pedidos WHERE tenant_id=?")) {ps.setInt(1,first);try(var rs=ps.executeQuery()){rs.next();assertThat(rs.getInt(1)).isEqualTo(4);}}
    }
    @Test void reactivarNoRenuevaNiRestauraSoporte() throws Exception {
        var before=new TenantDAO().buscarPorId(first);dao.cambiarEstado(first,false,"Activa "+key);dao.cambiarEstado(first,true,"Activa "+key);
        var after=new TenantDAO().buscarPorId(first);assertThat(after.isActivo()).isTrue();assertThat(after.getFechaVencimientoPlan()).isEqualTo(before.getFechaVencimientoPlan());assertThat(after.getPlan()).isEqualTo(before.getPlan());
        assertThat(new SoporteDAO().obtenerPermisoActivo(first,admin)).isNull();
    }
    @Test void nombreIncorrectoYEstadoRepetidoNoModificanRegistro() throws Exception {
        assertThatThrownBy(()->dao.cambiarEstado(first,false,"otra tienda")).isInstanceOf(IllegalArgumentException.class);
        assertThat(new TenantDAO().buscarPorId(first).isActivo()).isTrue();assertThat(new TenantDAO().buscarPorId(first).getFechaCierreProgramado()).isNotNull();
        assertThatThrownBy(()->dao.cambiarEstado(first,true,"Activa "+key)).isInstanceOf(IllegalStateException.class);
    }
    @Test void listaIncluyeInactivasYSoloMetadatos() throws Exception {
        var rows=dao.listarLibrerias();var selected=rows.stream().filter(row->((Number)row.get("id")).intValue()==second).findFirst().orElseThrow();
        assertThat(selected).containsKeys("nombre","slug","plan","activo","fechaCreacion").doesNotContainKeys("password_hash","email","dni");
    }
}
