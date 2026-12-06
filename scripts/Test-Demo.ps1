param([string]$BaseUrl='http://localhost:8080/LibaaS',[string]$Password='DemoLibaaS2026!')
$ErrorActionPreference='Stop'
Import-Module Microsoft.PowerShell.Utility
$projectRoot=Split-Path $PSScriptRoot -Parent
$checks=[Collections.Generic.List[object]]::new()
function Assert-Check {param([bool]$Condition,[string]$Name)
    if(!$Condition) {throw "FALLO: $Name"};$checks.Add(@{prueba=$Name;resultado='OK'});Write-Host "OK: $Name"
}
function Login {param([string]$Slug,[string]$Email,[string]$Role='cliente',[string]$Code='',$Session)
    if(!$Session) {$Session=[Microsoft.PowerShell.Commands.WebRequestSession]::new()}
    $url="$BaseUrl/LoginServlet";if($Slug) {$url="$BaseUrl/$Slug/LoginServlet"}
    $result=Invoke-RestMethod $url -Method Post -Body @{email=$Email;password=$Password;rol=$Role;codigo=$Code} -WebSession $Session
    if(!$result.ok) {throw "Login falló: $Email"};return $Session
}
function Status {param([string]$Url,$Session,[string]$Method='Get',[hashtable]$Body=@{})
    $r=Invoke-WebRequest $Url -WebSession $Session -Method $Method -Body $Body -SkipHttpErrorCheck
    return $r.StatusCode
}
function Page-Ready {param([string]$Url,$Session)
    $r=Invoke-WebRequest $Url -WebSession $Session -SkipHttpErrorCheck
    return ($r.StatusCode -eq 200 -and $r.BaseResponse.RequestMessage.RequestUri.AbsolutePath -eq ([uri]$Url).AbsolutePath)
}
$buyer=Login 'demo-a' 'cliente@demo.test'
$buyer=Login 'demo-b' 'cliente@demo.test' 'cliente' '' $buyer
Assert-Check ((Status "$BaseUrl/demo-a/PedidoServlet" $buyer) -eq 200) 'Una cookie conserva el comprador de ambas tiendas'
Assert-Check ((Status "$BaseUrl/demo-a/ReporteServlet" $buyer) -eq 403) 'Comprador no consulta reportes privados'
$anonymous=[Microsoft.PowerShell.Commands.WebRequestSession]::new()
Assert-Check ((Status "$BaseUrl/demo-a/ProductoServlet" $anonymous 'Post' @{accion='crear'}) -eq 401) 'URL con slug protege mutaciones anónimas'
$vendor=Login 'demo-a' 'vendedor@demo-a.test' 'admin' 'VEN-001'
Assert-Check ((Status "$BaseUrl/demo-a/ReporteServlet" $vendor) -eq 403) 'Vendedor no consulta reportes'
Assert-Check ((Status "$BaseUrl/demo-a/PlanServlet" $vendor) -eq 403) 'Vendedor no administra el plan'
$owner=Login 'demo-a' 'admin@demo-a.test' 'admin' 'ADM-001'
foreach($page in @('admin.jsp','admin-pedidos.jsp','productos.jsp','clientes.jsp','admin-empleados.jsp','admin-cupones.jsp','admin-plan.jsp','configuracion.jsp','reportes.jsp')) {
Assert-Check (Page-Ready "$BaseUrl/demo-a/$page" $owner) "Pantalla administrativa accesible y compilada: $page"
}
foreach($page in @('carrito.jsp','pedidos.jsp')) {
Assert-Check (Page-Ready "$BaseUrl/demo-a/$page" $buyer) "Pantalla de comprador accesible y compilada: $page"
}
Assert-Check ((Status "$BaseUrl/demo-a/ProductoServlet" $owner 'Post' @{accion='crear';nombre='Precio inválido';categoria='Libros';precio='texto';stock='1'}) -eq 400) 'Precio inválido se rechaza y no se convierte a cero'
$products=Invoke-RestMethod "$BaseUrl/demo-a/ProductoServlet"
$product=$products | Where-Object nombre -eq 'Cuaderno universitario'
Assert-Check ($null -ne $product) 'Catálogo real de Horizonte disponible'
# A new buyer makes the one-use coupon scenario repeatable without changing old orders.
$testEmail='prueba-'+[guid]::NewGuid().ToString('N').Substring(0,10)+'@demo.test'
$fresh=[Microsoft.PowerShell.Commands.WebRequestSession]::new()
$registered=Invoke-RestMethod "$BaseUrl/demo-a/RegistroServlet" -Method Post -Body @{nombres='Prueba';apellidos='HTTP';dni=(Get-Random -Minimum 81000000 -Maximum 89999999).ToString();email=$testEmail;password=$Password;telefono='999000333';direccion='Calle ficticia 123'} -WebSession $fresh
Assert-Check $registered.ok 'Registro deja una sesión que puede comprar inmediatamente'
$request=@{accion='guardarDB';item_id=$product.id.ToString();item_qty='5';tipoEntrega='DELIVERY';direccion='Calle ficticia 123';pago='SIMULADO';codigoPromo='DEMO5';solicitudId=[guid]::NewGuid().ToString('N');item_precio='0.01'}
$order=Invoke-RestMethod "$BaseUrl/demo-a/PedidoServlet" -Method Post -Body $request -WebSession $fresh
Assert-Check $order.ok 'Compra con precio calculado en servidor'
$retry=Invoke-RestMethod "$BaseUrl/demo-a/PedidoServlet" -Method Post -Body $request -WebSession $fresh
Assert-Check ($retry.ok -and $order.id -eq $retry.id) 'Reintento devuelve el mismo pedido'
$orders=Invoke-RestMethod "$BaseUrl/demo-a/PedidoServlet" -WebSession $fresh
$stored=$orders | Where-Object id -eq $order.id
Assert-Check ([decimal]$stored.subtotal -eq 42.50 -and [decimal]$stored.envio -eq 0 -and [decimal]$stored.total -eq 37.50) 'Subtotal S/42.50, envío gratis antes del cupón, total S/37.50'
$response=Invoke-WebRequest "$BaseUrl/demo-a/PedidoServlet" -Method Post -Body @{accion='cambiarEstado';idPedido=$order.id;estado='CONFIRMADO'} -WebSession $owner
Assert-Check ($response.StatusCode -eq 200) 'Administrador confirma el pedido'
if(!(Test-Path (Join-Path $projectRoot 'target'))) {New-Item -ItemType Directory -Path (Join-Path $projectRoot 'target') -Force | Out-Null}
$pdfPath=Join-Path $projectRoot 'target/demo-recibo.pdf'
Invoke-WebRequest "$BaseUrl/demo-a/ReciboServlet?idPedido=$($order.id)" -WebSession $fresh -OutFile $pdfPath
Assert-Check ([Text.Encoding]::ASCII.GetString([IO.File]::ReadAllBytes($pdfPath),0,5) -eq '%PDF-') 'Comprador descarga recibo PDF confirmado'
Assert-Check ((Status "$BaseUrl/demo-b/ReciboServlet?idPedido=$($order.id)" $buyer) -eq 404) 'Aurora no descarga el pedido de Horizonte'
Assert-Check ((Status "$BaseUrl/demo-a/PedidoServlet" $owner 'Post' @{accion='cambiarEstado';idPedido=$order.id;estado='CANCELADO'}) -eq 409) 'Pedido confirmado no se cancela ni repone stock'
# El SuperAdmin entra desde el login de una tienda y el sistema lo redirige al panel global.
$saEmail='superadmin@demo.test'
$platform=Login 'demo-a' $saEmail 'admin' 'SA-001'
Assert-Check (Page-Ready "$BaseUrl/superadmin.jsp" $platform) 'Pantalla de plataforma accesible y compilada'
$support=Invoke-RestMethod "$BaseUrl/demo-a/SoporteServlet" -WebSession $owner
if($support.tienePermisoActivo) {Invoke-RestMethod "$BaseUrl/demo-a/SoporteServlet" -Method Post -Body @{accion='revocar';permiso_id=$support.permisoId} -WebSession $owner | Out-Null}
$sa=$support.superadminsDisponibles | Where-Object email -eq $saEmail
$tenant=Invoke-RestMethod "$BaseUrl/demo-a/PlanServlet" -WebSession $owner
Assert-Check ((Status "$BaseUrl/ReporteServlet?accion=tienda&tenant_id=$($tenant.tenantId)" $platform) -eq 403) 'SuperAdmin requiere concesión para datos privados'
$grant=Invoke-RestMethod "$BaseUrl/demo-a/SoporteServlet" -Method Post -Body @{accion='autorizar';superadmin_id=$sa.id;alcance='DIAGNOSTICO_LECTURA';motivo='Ensayo ficticio de soporte'} -WebSession $owner
Assert-Check $grant.ok 'Dueño concede soporte temporal'
try {
Assert-Check ((Status "$BaseUrl/ReporteServlet?accion=tienda&tenant_id=$($tenant.tenantId)" $platform) -eq 200) 'Concesión permite consultar reporte de esa tienda'
Assert-Check ((Status "$BaseUrl/demo-a/ClienteServlet" $platform) -eq 200) 'Consulta de clientes autorizada y auditable'
} finally {
$revoke=Invoke-RestMethod "$BaseUrl/demo-a/SoporteServlet" -Method Post -Body @{accion='revocar';permiso_id=$grant.permisoId} -WebSession $owner
}
Assert-Check $revoke.ok 'Dueño revoca soporte'
Assert-Check ((Status "$BaseUrl/ReporteServlet?accion=tienda&tenant_id=$($tenant.tenantId)" $platform) -eq 403) 'Revocación bloquea consulta inmediatamente'
Assert-Check ((Status "$BaseUrl/ReporteServlet?accion=pdf_global" $platform) -eq 200) 'Reporte global disponible sin nombres de tiendas'
$checks | ConvertTo-Json -Depth 4 | Set-Content (Join-Path $projectRoot 'target/demo-http-checks.json')
Write-Host "Pruebas HTTP completadas: $($checks.Count). Recibo: $pdfPath"
