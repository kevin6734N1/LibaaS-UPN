param([string]$BaseUrl='http://localhost:8080/LibaaS', [string]$Password='DemoLibaaS2026!', [switch]$Restock)
$ErrorActionPreference='Stop'
$ready=$false
for($attempt=0;$attempt -lt 30;$attempt++) {
    try {if((Invoke-RestMethod "$BaseUrl/health" -TimeoutSec 2).status -eq 'UP') {$ready=$true;break}} catch {}
    Start-Sleep -Seconds 1
}
if(!$ready) {throw 'La aplicación no está disponible; consulta docker compose logs app'}
function Api {param([string]$Url,[hashtable]$Body,$Session)
    $result=Invoke-RestMethod -Uri $Url -Method Post -Body $Body -WebSession $Session
    if(!$result.ok) {throw "$Url : $($result.error)"};return $result
}
$samples=@(
    @{nombre='Pack de libros escolares';categoria='Libros';precio='89.90';imagen='images/productos/pack-libros.png'},
    @{nombre='Cuaderno universitario';categoria='Cuadernos';precio='8.50';imagen='images/productos/agenda-escolar.png'},
    @{nombre='Lapiceros de colores';categoria='Lapiceros';precio='25.00';imagen='images/productos/lapiceros-faber.png'},
    @{nombre='Mochila escolar';categoria='Mochilas';precio='65.00';imagen='images/productos/mochila-escolar.png'},
    @{nombre='Acuarelas profesionales';categoria='Arte';precio='38.90';imagen='images/productos/acuarelas.png'},
    @{nombre='Pizarra para oficina';categoria='Oficina';precio='120.00';imagen='images/productos/pizarra-acrilica.png'}
)
foreach($shop in @(@{slug='demo-a';nombre='Librería Horizonte';plan='PLUS';color='#1259C3'},@{slug='demo-b';nombre='Librería Aurora';plan='BASICO';color='#6d28d9'})) {
    $slug=$shop.slug;$store="$BaseUrl/$slug"
    $session=[Microsoft.PowerShell.Commands.WebRequestSession]::new()
    $check=Invoke-WebRequest "$store/" -SkipHttpErrorCheck
    if($check.StatusCode -eq 404) {
        Api "$BaseUrl/registro-tienda" @{slug=$slug;nombreTienda=$shop.nombre;direccion='Av. de la Demo 123, Lima';telefono='999000111';emailContacto="contacto@$slug.test";plan=$shop.plan;metodoPago='SIMULADO_PROTOTIPO';nombreAdmin='Dueño de demostración';emailAdmin="admin@$slug.test";passwordAdmin=$Password;codigoEmpleado='ADM-001';formato='json'} $session | Out-Null
    }
    Api "$store/LoginServlet" @{email="admin@$slug.test";password=$Password;codigo='ADM-001';rol='admin'} $session | Out-Null
    Api "$store/ConfiguracionServlet" @{nombre=$shop.nombre;deliveryActivo=($slug -eq 'demo-a').ToString();cuponesActivos='true';colorPrimario=$shop.color;colorSecundario='#6c757d'} $session | Out-Null
    $products=Invoke-RestMethod "$store/ProductoServlet" -WebSession $session
    foreach($sample in $samples) {
        $name=$sample.nombre+ $(if($slug -eq 'demo-b') {' Aurora'} else {''})
        if($products.nombre -notcontains $name) {
            $body=@{accion='crear';nombre=$name;categoria=$sample.categoria;precio=$sample.precio;stock='20';imagen=$sample.imagen;descripcion='Producto ficticio para la demostración local';etiqueta='NUEVO'}
            Api "$store/ProductoServlet" $body $session | Out-Null
        } elseif($Restock) {
            $p=$products | Where-Object nombre -eq $name
            Api "$store/ProductoServlet" @{accion='editar';id=$p.id;nombre=$p.nombre;descripcion=$p.descripcion;categoria=$p.categoria;precio=$sample.precio;stock='20';imagen=$p.imagen;etiqueta=$p.etiqueta} $session | Out-Null
        }
    }
    $employees=Invoke-RestMethod "$store/EmpleadoServlet" -WebSession $session
    if($employees.vendedores.email -notcontains "vendedor@$slug.test") {Api "$store/EmpleadoServlet" @{accion='crear';nombre='Vendedor de demostración';email="vendedor@$slug.test";password=$Password;codigoEmpleado='VEN-001'} $session | Out-Null}
    $coupons=Invoke-RestMethod "$store/CuponServlet?accion=listar" -WebSession $session
    if($coupons.cupones.codigo -notcontains 'DEMO5') {Api "$store/CuponServlet" @{accion='crear';codigo='DEMO5';tipo='MONTO_FIJO';valor='5'} $session | Out-Null}
    $client=[Microsoft.PowerShell.Commands.WebRequestSession]::new()
    $login=Invoke-RestMethod "$store/LoginServlet" -Method Post -Body @{email='cliente@demo.test';password=$Password;rol='cliente'} -WebSession $client
    if(!$login.ok) {Api "$store/RegistroServlet" @{nombres='Cliente';apellidos='Demo';dni='80000001';email='cliente@demo.test';telefono='999000222';direccion='Calle de prueba 123';password=$Password} $client | Out-Null}
    Write-Host "Demo lista: $store/ (cuentas y productos existentes conservados)"
}
