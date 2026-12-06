package libreria.dao;

import libreria.models.*;
import libreria.util.*;
import org.junit.jupiter.api.*;
import java.util.*;
import java.util.concurrent.*;
import java.sql.*;
import static org.assertj.core.api.Assertions.*;

/** Real MySQL regressions; all writes are restricted to the disposable test schema. */
class IntegridadSaaSTest {
    private Tenant tenant;
    private final List<Integer> created = new ArrayList<>();
    private final List<String> allocated = new ArrayList<>();
    private final List<Integer> globalAdmins = new ArrayList<>();
    @BeforeEach void setup() throws Exception {
        System.setProperty("db.host",TestEnv.get("DB_HOST","127.0.0.1"));
        System.setProperty("db.port",TestEnv.get("DB_PORT","3307"));
        System.setProperty("db.name","libaas_upn_test");
        System.setProperty("db.user",TestEnv.get("DB_USER","libaas_app"));
        System.setProperty("db.password",TestEnv.get("DB_PASSWORD",""));
        ConexionBD.recargarConfiguracion();
        try (var con=ConexionBD.getConexion()) { assertThat(con.getCatalog()).isEqualTo("libaas_upn_test"); }
        tenant=new Tenant(); tenant.setSlug("integridad-test"); tenant.setNombre("Tienda original"); tenant.setSerie("X001"); tenant.setPlan("BASICO");
        assertThat(new TenantDAO().guardar(tenant)).isTrue(); created.add(tenant.getId());
    }
    @AfterEach void cleanup() throws Exception {
        try (var con=ConexionBD.getConexion()) {
            assertThat(con.getCatalog()).isEqualTo("libaas_upn_test");
            for (int id:created) {
                try(var ps=con.prepareStatement("DELETE i FROM pedido_items i JOIN pedidos p ON p.id=i.pedido_id WHERE p.tenant_id=?")) {ps.setInt(1,id);ps.executeUpdate();}
                for (String table:List.of("codigos_promo_usos","comprobantes","pedidos","preferencias_accesibilidad","clientes","productos","administradores","categorias","permisos_soporte","auditoria_soporte")) {
                    try(var ps=con.prepareStatement("DELETE FROM "+table+" WHERE tenant_id=?")) {ps.setInt(1,id);ps.executeUpdate();}
                }
                try(var ps=con.prepareStatement("DELETE FROM tenants WHERE id=?")) {ps.setInt(1,id);ps.executeUpdate();}
            }
            for(String serie:allocated) try(var ps=con.prepareStatement("DELETE FROM series_historial WHERE serie=?")) {ps.setString(1,serie);ps.executeUpdate();}
            for(int id:globalAdmins) try(var ps=con.prepareStatement("DELETE FROM administradores WHERE id=? AND tenant_id IS NULL")) {ps.setInt(1,id);ps.executeUpdate();}
        } finally { TenantContext.clear(); for(String key:List.of("db.host","db.port","db.name","db.user","db.password")) System.clearProperty(key); ConexionBD.recargarConfiguracion(); }
    }
    private Cliente cliente(String suffix) {
        Cliente c=new Cliente();c.setTenantId(tenant.getId());c.setNombres("Cliente");c.setApellidos(suffix);c.setDni(suffix.equals("uno")?"80100001":"80100002");
        c.setEmail(suffix+"@integridad.test");c.setPasswordHash("Demo12345!");c.setTelefono("987654321");c.setDireccion("Calle de prueba 123");
        assertThat(new ClienteDAO().registrar(c)).isTrue();return new ClienteDAO().buscarPorEmail(tenant.getId(),c.getEmail());
    }
    private Producto producto(String name,int stock) {
        Producto p=new Producto();p.setTenantId(tenant.getId());p.setNombre(name);p.setPrecio(25);p.setStock(stock);p.setCategoria("General");p.setImagen("images/productos.png");
        int id=new ProductoDAO().crear(p);assertThat(id).isPositive();p.setId(id);return p;
    }
    private Pedido pedido(Producto p,String key) {
        Pedido order=new Pedido();order.setTenantId(tenant.getId());order.setItems(List.of(new Pedido.ItemPedido(p,1)));order.calcularSubtotal();order.calcularTotales(true);
        order.setSolicitudId(key);order.setSolicitudHash("same-payload");order.setTipoEntrega("RECOJO");return order;
    }
    private List<Boolean> paralelo(Callable<Boolean> first,Callable<Boolean> second) throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch go=new CountDownLatch(1);
        try {
            var a=pool.submit(()->{go.await();return first.call();});var b=pool.submit(()->{go.await();return second.call();});go.countDown();
            return List.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS));
        } finally {pool.shutdownNow();}
    }
    @Test void reintentoConcurrenteCreaUnPedidoYDescuentaUnaUnidad() throws Exception {
        Cliente c=cliente("uno");Producto p=producto("Cuaderno",10);Pedido a=pedido(p,"same-request"),b=pedido(p,"same-request");
        assertThat(paralelo(()->new PedidoDAO().crear(a,c.getId()),()->new PedidoDAO().crear(b,c.getId()))).containsOnly(true);
        assertThat(a.getId()).isEqualTo(b.getId());assertThat(new ProductoDAO().buscarPorId(tenant.getId(),p.getId()).getStock()).isEqualTo(9);
        assertThat(new PedidoDAO().listarPorCliente(tenant.getId(),c.getId())).hasSize(1);
    }
    @Test void ultimaUnidadSoloTieneUnComprador() throws Exception {
        Cliente a=cliente("uno"),b=cliente("dos");Producto p=producto("Última unidad",1);
        assertThat(paralelo(()->comprar(p,a,"last-a"),()->comprar(p,b,"last-b"))).containsExactlyInAnyOrder(true,false);
        assertThat(new ProductoDAO().buscarPorId(tenant.getId(),p.getId()).getStock()).isZero();
    }
    private boolean comprar(Producto p,Cliente c,String key) {try{return new PedidoDAO().crear(pedido(p,key),c.getId());}catch(StockInsuficienteException e){return false;}}
    @Test void ultimoCupoDeProductoSoloPermiteUnaAlta() throws Exception {
        for(int i=0;i<24;i++) producto("Producto "+i,1);
        assertThat(paralelo(()->altaProducto("A"),()->altaProducto("B"))).containsExactlyInAnyOrder(true,false);
        assertThat(new ProductoDAO().contarProductosActivos(tenant.getId())).isEqualTo(25);
    }
    private boolean altaProducto(String suffix) {
        Producto p=new Producto();p.setTenantId(tenant.getId());p.setNombre("Cupo "+suffix);p.setPrecio(1);p.setStock(1);
        try{return new ProductoDAO().crear(p)>0;}catch(IllegalStateException e){return false;}
    }
    @Test void ultimoCupoDeVendedorSoloPermiteUnaAlta() throws Exception {
        assertThat(altaVendedor("inicial")).isTrue();
        assertThat(paralelo(()->altaVendedor("a"),()->altaVendedor("b"))).containsExactlyInAnyOrder(true,false);
        assertThat(new AdministradorDAO().contarVendedoresActivos(tenant.getId())).isEqualTo(2);
    }
    private boolean altaVendedor(String suffix) {
        Administrador v=new Administrador();v.setTenantId(tenant.getId());v.setNombre(suffix);v.setEmail(suffix+"@integridad.test");v.setCodigoEmpleado(suffix);
        try{return new AdministradorDAO().crearVendedor(v,"Demo12345!");}catch(IllegalStateException e){return false;}
    }
    @Test void reciboConservaNombresYDatosDeLaCompra() throws Exception {
        Cliente c=cliente("uno");Producto p=producto("Nombre original",10);Pedido order=pedido(p,"historic-request");
        assertThat(new PedidoDAO().crear(order,c.getId())).isTrue();
        p.setNombre("Nombre cambiado");assertThat(new ProductoDAO().editar(p)).isTrue();
        tenant.setNombre("Tienda cambiada");assertThat(new TenantDAO().actualizarConfiguracion(tenant)).isTrue();
        Pedido stored=new PedidoDAO().buscarPorId(tenant.getId(),order.getId());
        assertThat(stored.getItems().get(0).getProducto().getNombre()).isEqualTo("Nombre original");
        assertThat(stored.getTiendaHistorica().getNombre()).isEqualTo("Tienda original");
        assertThat(new PedidoDAO().cambiarEstado(tenant.getId(),order.getId(),"CONFIRMADO",null)).isTrue();
        assertThat(new PedidoDAO().cambiarEstado(tenant.getId(),order.getId(),"CANCELADO",null)).isFalse();
    }
    @Test void altaInicializaTreintaDiasYLaSerieNoSeReutiliza() throws Exception {
        Tenant next=new Tenant();next.setSlug("integridad-alta");next.setNombre("Nueva");next.setPlan("PLUS");
        Administrador admin=new Administrador();admin.setNombre("Dueño");admin.setEmail("owner@integridad.test");admin.setCodigoEmpleado("ADM-001");
        assertThat(new TenantDAO().crearTenantConAdmin(next,admin,"Demo12345!")).isTrue();
        created.add(next.getId());allocated.add(next.getSerie());
        Tenant stored=new TenantDAO().buscarPorId(next.getId());
        assertThat(stored.getFechaVencimientoPlan()).isAfter(new java.util.Date(System.currentTimeMillis()+29L*86400000));
        try(var con=ConexionBD.getConexion();var ps=con.prepareStatement("DELETE FROM tenants WHERE id=?")){ps.setInt(1,next.getId());ps.executeUpdate();}
        assertThat(new TenantDAO().obtenerSiguienteSerie()).isEqualTo("Z001");
    }
    @Test void purgaSoloBorraLaTiendaVencidaYEsIdempotente(@org.junit.jupiter.api.io.TempDir java.nio.file.Path root) throws Exception {
        Cliente c=cliente("uno");Producto p=producto("Para purga",10);
        assertThat(new PedidoDAO().crear(pedido(p,"purge-request"),c.getId())).isTrue();
        try(var con=ConexionBD.getConexion();var ps=con.prepareStatement("UPDATE tenants SET fecha_cierre_programado=DATE_SUB(NOW(),INTERVAL 1 MINUTE) WHERE id=?")) {ps.setInt(1,tenant.getId());ps.executeUpdate();}
        System.setProperty("libaas.uploads.dir",root.toString());TenantContext.setCurrentTenant(tenant);
        java.nio.file.Path other=root.resolve("2");java.nio.file.Files.createDirectories(other);
        java.nio.file.Files.writeString(other.resolve("conservar.txt"),"Otra tienda");
        UploadService.guardarImagen(new byte[]{(byte)0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a},"demo.png");
        try {
            assertThat(new TenantCleanup().run()).isEqualTo(1);
            assertThat(java.nio.file.Files.exists(root.resolve(Integer.toString(tenant.getId())))).isFalse();
            assertThat(java.nio.file.Files.exists(other.resolve("conservar.txt"))).isTrue();
        } finally {System.clearProperty("libaas.uploads.dir");}
        assertThat(new TenantCleanup().purge(tenant.getId())).isFalse();
        assertThat(new TenantDAO().buscarPorId(tenant.getId())).isNull();
        assertThat(new TenantDAO().buscarPorSlug("brenda")).isNotNull();
        try(var con=ConexionBD.getConexion();var ps=con.prepareStatement("DELETE FROM purgas_archivos WHERE tenant_id=?")) {ps.setInt(1,tenant.getId());ps.executeUpdate();}
    }
    @Test void renovarImpideUnaPurgaQueYaHabiaSidoProgramada() throws Exception {
        try(var con=ConexionBD.getConexion();var ps=con.prepareStatement("UPDATE tenants SET fecha_cierre_programado=DATE_SUB(NOW(),INTERVAL 1 MINUTE) WHERE id=?")) {ps.setInt(1,tenant.getId());ps.executeUpdate();}
        assertThat(new TenantDAO().renovarPlan(tenant.getId(),new java.util.Date(System.currentTimeMillis()+30L*86400000))).isTrue();
        assertThat(new TenantCleanup().purge(tenant.getId())).isFalse();
        assertThat(new TenantDAO().buscarPorId(tenant.getId())).isNotNull();
    }
    @Test void soporteComparteRelojConMysqlYRespetaVencimientoYRevocacion() throws Exception {
        int saId;
        try(var con=ConexionBD.getConexion();var ps=con.prepareStatement("INSERT INTO administradores (nombre,email,password_hash,codigo_empleado,rol) VALUES ('Prueba soporte','soporte@integridad.test','hash-no-login','SA-TEST','SUPERADMIN')",Statement.RETURN_GENERATED_KEYS)) {
            ps.executeUpdate();try(var keys=ps.getGeneratedKeys()) {keys.next();saId=keys.getInt(1);globalAdmins.add(saId);}
        }
        SoporteDAO dao=new SoporteDAO();
        var granted=dao.concederPermiso(tenant.getId(),saId,"DIAGNOSTICO_LECTURA","Ensayo");
        assertThat(dao.obtenerPermisoActivo(tenant.getId(),saId)).isNotNull();
        assertThat(dao.revocarPermiso(tenant.getId(),granted.getId())).isTrue();
        assertThat(dao.obtenerPermisoActivo(tenant.getId(),saId)).isNull();
        granted=dao.concederPermiso(tenant.getId(),saId,"DIAGNOSTICO_LECTURA","Ensayo vencimiento");
        try(var con=ConexionBD.getConexion();var ps=con.prepareStatement("UPDATE permisos_soporte SET fecha_fin=DATE_SUB(NOW(),INTERVAL 1 SECOND) WHERE id=?")) {ps.setInt(1,granted.getId());ps.executeUpdate();}
        assertThat(dao.obtenerPermisoActivo(tenant.getId(),saId)).isNull();
    }
    @Test void listarPorClienteYListarPaginadoAdjuntanItemsSinMezclarNiPerder() throws Exception {
        Cliente c = cliente("items");
        Producto alpha = producto("Libro Alpha", 10); // helper: precio 25, imagen images/productos.png
        Producto beta = new Producto(); // precio e imagen distintos para que cada campo sea discriminante
        beta.setTenantId(tenant.getId()); beta.setNombre("Libro Beta"); beta.setPrecio(30);
        beta.setStock(10); beta.setCategoria("General"); beta.setImagen("images/beta.png");
        int idBeta = new ProductoDAO().crear(beta); assertThat(idBeta).isPositive(); beta.setId(idBeta);

        Pedido orderA = pedido(alpha, "req-order-a");
        orderA.getItems().get(0).setCantidad(2);
        orderA.calcularSubtotal();
        orderA.calcularTotales(true);

        Pedido orderB = pedido(beta, "req-order-b");

        Pedido orderC = new Pedido(); // pedido multilinea: dos lineas de item en el mismo pedido
        orderC.setTenantId(tenant.getId());
        orderC.setItems(List.of(new Pedido.ItemPedido(alpha, 1), new Pedido.ItemPedido(beta, 2)));
        orderC.calcularSubtotal();
        orderC.calcularTotales(true);
        orderC.setSolicitudId("req-order-c");
        orderC.setSolicitudHash("same-payload");
        orderC.setTipoEntrega("RECOJO");

        Pedido orderVacio = new Pedido();
        orderVacio.setTenantId(tenant.getId());
        orderVacio.setItems(List.of());
        orderVacio.calcularTotales(true);
        orderVacio.setSolicitudId("req-order-vacio");
        orderVacio.setSolicitudHash("hash-vacio");
        orderVacio.setTipoEntrega("RECOJO");

        PedidoDAO dao = new PedidoDAO();
        assertThat(dao.crear(orderA, c.getId())).isTrue();
        assertThat(dao.crear(orderB, c.getId())).isTrue();
        assertThat(dao.crear(orderC, c.getId())).isTrue();
        assertThat(dao.crear(orderVacio, c.getId())).isTrue();

        // Items esperados por pedido: nombre -> {qty, precio, img}
        Map<String, Map<String, Object[]>> esperado = new HashMap<>();
        esperado.put(orderA.getId(), Map.of("Libro Alpha", new Object[]{2, 25.0, "images/productos.png"}));
        esperado.put(orderB.getId(), Map.of("Libro Beta", new Object[]{1, 30.0, "images/beta.png"}));
        esperado.put(orderC.getId(), Map.of(
                "Libro Alpha", new Object[]{1, 25.0, "images/productos.png"},
                "Libro Beta", new Object[]{2, 30.0, "images/beta.png"}));
        esperado.put(orderVacio.getId(), Map.of());
        Set<String> idsEsperados = esperado.keySet();

        // 1. Contrato listarPorCliente: los 4 pedidos con sus items exactos
        List<Map<String, Object>> porCliente = dao.listarPorCliente(tenant.getId(), c.getId());
        assertThat(porCliente).extracting(p -> (String) p.get("id"))
                .containsExactlyInAnyOrderElementsOf(idsEsperados);
        validarItemsDeLosPedidos(porCliente, esperado);

        // 2. Contrato listarPaginado: pagina completa
        List<Map<String, Object>> paginaCompleta = dao.listarPaginado(tenant.getId(), 1, 10);
        assertThat(paginaCompleta).extracting(p -> (String) p.get("id"))
                .containsExactlyInAnyOrderElementsOf(idsEsperados);
        validarItemsDeLosPedidos(paginaCompleta, esperado);

        // 3. Paginas parciales (limite 2): identidad, contenido y continuidad sin repeticion
        List<Map<String, Object>> pagina1 = dao.listarPaginado(tenant.getId(), 1, 2);
        List<Map<String, Object>> pagina2 = dao.listarPaginado(tenant.getId(), 2, 2);
        validarItemsDeLosPedidos(pagina1, esperado);
        validarItemsDeLosPedidos(pagina2, esperado);
        Set<String> idsPagina1 = new HashSet<>();
        Set<String> idsPagina2 = new HashSet<>();
        for (Map<String, Object> p : pagina1) idsPagina1.add((String) p.get("id"));
        for (Map<String, Object> p : pagina2) idsPagina2.add((String) p.get("id"));
        assertThat(idsPagina1).hasSize(2);
        assertThat(idsPagina2).hasSize(2);
        assertThat(idsPagina1).doesNotContainAnyElementsOf(idsPagina2);
        Set<String> unionPaginas = new HashSet<>(idsPagina1);
        unionPaginas.addAll(idsPagina2);
        assertThat(unionPaginas).containsExactlyInAnyOrderElementsOf(idsEsperados);
    }

    @SuppressWarnings("unchecked")
    private void validarItemsDeLosPedidos(List<Map<String, Object>> lista,
                                          Map<String, Map<String, Object[]>> esperado) {
        for (Map<String, Object> pedido : lista) {
            assertThat(pedido).containsKey("items");
            List<Map<String, Object>> items = (List<Map<String, Object>>) pedido.get("items");
            Map<String, Object[]> esperados = esperado.get(pedido.get("id"));
            assertThat(items).isNotNull().hasSize(esperados.size());
            assertThat(items).extracting(item -> item.get("nombre"))
                    .containsExactlyInAnyOrderElementsOf(esperados.keySet());
            for (Map<String, Object> item : items) {
                assertThat(item).containsOnlyKeys("nombre", "img", "qty", "precio");
                Object[] valores = esperados.get(item.get("nombre"));
                assertThat(valores)
                        .as("item %s no pertenece al pedido %s", item.get("nombre"), pedido.get("id"))
                        .isNotNull();
                assertThat(item.get("qty")).isEqualTo(valores[0]);
                assertThat(item.get("precio")).isEqualTo(valores[1]);
                assertThat(item.get("img")).isEqualTo(valores[2]);
            }
        }
    }
}
