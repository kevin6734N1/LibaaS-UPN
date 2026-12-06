package libreria.util;

/** Explicit provisioning command. Does not run during application startup. */
public final class Bootstrap {
    public static void main(String[] args) throws Exception {
        String email=System.getenv().getOrDefault("LIBAAS_SUPERADMIN_EMAIL","superadmin@libaas.test");
        String codigo=System.getenv().getOrDefault("LIBAAS_SUPERADMIN_CODE","SA-001");
        try(var con=ConexionBD.getConexion()) {
            try(var ps=con.prepareStatement("SELECT COUNT(*) FROM administradores WHERE tenant_id IS NULL AND rol='SUPERADMIN'")) {
                try(var rs=ps.executeQuery()) {rs.next();if(rs.getInt(1)>0) {System.out.println("SuperAdmin existente conservado.");return;}}
            }
            String password=System.getenv("LIBAAS_SUPERADMIN_PASSWORD");
            if(password==null || password.length()<12) throw new IllegalArgumentException("Define LIBAAS_SUPERADMIN_PASSWORD con al menos 12 caracteres.");
            try(var ps=con.prepareStatement("INSERT INTO administradores (nombre,email,password_hash,codigo_empleado,tenant_id,rol,activo) VALUES (?,?,?,?,NULL,'SUPERADMIN',1)")) {
                ps.setString(1,"Administrador de plataforma");ps.setString(2,email);
                ps.setString(3,PasswordUtil.hash(password));ps.setString(4,codigo);ps.executeUpdate();
            }
            System.out.println("SuperAdmin inicial creado.");
        }
    }
}
