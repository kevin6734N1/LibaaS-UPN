package libreria.util;

import java.sql.*;
import java.nio.file.*;
import java.util.*;

/** Idempotent scheduled closure. Renewal and deletion share the same database mutex. */
public final class TenantCleanup {
    public int run() throws Exception {
        List<Integer> ids=new ArrayList<>();
        try(var con=ConexionBD.getConexion();var ps=con.prepareStatement("SELECT id FROM tenants WHERE fecha_cierre_programado <= NOW()" );var rs=ps.executeQuery()) {
            while(rs.next()) ids.add(rs.getInt(1));
        }
        int removed=0;
        for(int id:ids) if(purge(id)) removed++;
        retryFiles();
        return removed;
    }
    public boolean purge(int tenantId) throws Exception {
        if(tenantId<=0) throw new IllegalArgumentException("Tienda inválida");
        try(var con=ConexionBD.getConexion();var lock=new TenantWriteLock(con,tenantId)) {
            con.setAutoCommit(false);
            try {
                try(var ps=con.prepareStatement("SELECT id FROM tenants WHERE id=? AND fecha_cierre_programado <= NOW() FOR UPDATE")) {
                    ps.setInt(1,tenantId);try(var rs=ps.executeQuery()) {if(!rs.next()) {con.rollback();return false;}}
                }
                execute(con,"DELETE i FROM pedido_items i JOIN pedidos p ON p.id=i.pedido_id WHERE p.tenant_id=?",tenantId);
                for(String table:List.of("codigos_promo_usos","comprobantes","pedidos","preferencias_accesibilidad","clientes","productos","categorias","codigos_promo","auditoria_soporte","permisos_soporte","administradores"))
                    execute(con,"DELETE FROM "+table+" WHERE tenant_id=?",tenantId);
                execute(con,"INSERT IGNORE INTO purgas_archivos (tenant_id) VALUES (?)",tenantId);
                execute(con,"DELETE FROM tenants WHERE id=?",tenantId);
                // series_historial deliberately survives: A001-Z001 are never recycled.
                con.commit();return true;
            } catch(Exception e) {con.rollback();throw e;}
        }
    }
    private void execute(Connection con,String sql,int id) throws SQLException {
        try(var ps=con.prepareStatement(sql)) {ps.setInt(1,id);ps.executeUpdate();}
    }
    private void retryFiles() throws Exception {
        List<Integer> ids=new ArrayList<>();
        try(var con=ConexionBD.getConexion();var ps=con.prepareStatement("SELECT tenant_id FROM purgas_archivos");var rs=ps.executeQuery()) {while(rs.next()) ids.add(rs.getInt(1));}
        Path root=UploadService.getUploadsDir().getCanonicalFile().toPath();
        for(int id:ids) {
            Path folder=root.resolve(Integer.toString(id));
            if(!folder.toFile().getCanonicalFile().toPath().startsWith(root) || Files.isSymbolicLink(folder))
                throw new SecurityException("Directorio de tienda fuera del almacenamiento");
            if(Files.exists(folder,LinkOption.NOFOLLOW_LINKS)) try(var paths=Files.walk(folder)) {
                for(Path path:paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
            try(var con=ConexionBD.getConexion()) {execute(con,"DELETE FROM purgas_archivos WHERE tenant_id=?",id);}
        }
    }
}
