const {test}=require('node:test');
const assert=require('node:assert/strict');
const {demoReport,dateRange,filterLibraries,active}=require('../../WebContent/js/plataforma.js');
for(const period of ['semana','mes','anio']) {
  test('demo coherente: '+period,()=>{
    const data=demoReport(period,new Date(2026,9,12));
    assert.equal(data.stats.ingresos,data.ventasPorDia.reduce((sum,row)=>sum+row.valor,0));
    assert.equal(data.stats.pedidos,data.pedidosPorEstado.reduce((sum,row)=>sum+row.valor,0));
    assert.equal(data.stats.ventas,data.pedidosPorEstado.filter(row=>['CONFIRMADO','ENVIADO','ENTREGADO'].includes(row.label)).reduce((sum,row)=>sum+row.valor,0));
    assert.equal(data.stats.librerias,data.libreriasPorPlan.reduce((sum,row)=>sum+row.valor,0));
    assert.equal(data.origen,'demo');assert.equal(data.hasta,'2026-10-12');
  });
}
test('rango semanal sin desfase de fechas',()=>assert.deepEqual(dateRange('semana',new Date(2026,9,12)),['2026-10-06','2026-10-07','2026-10-08','2026-10-09','2026-10-10','2026-10-11','2026-10-12']));
test('mes corto y año bisiesto como LocalDate.minusMonths/Years',()=>{
  assert.equal(dateRange('mes',new Date(2026,2,31))[0],'2026-03-01');
  assert.equal(dateRange('anio',new Date(2024,1,29))[0],'2023-03-01');
});
test('busca por nombre sin tildes y por slug, filtra estado y plan',()=>{
  const rows=[{nombre:'Librería Horizonte',slug:'demo-a',activo:1,plan:'PLUS'},{nombre:'Aurora',slug:'demo-b',activo:false,plan:'BASICO'}];
  assert.deepEqual(filterLibraries(rows,'libreria','activas','PLUS'),[rows[0]]);
  assert.deepEqual(filterLibraries(rows,'demo-b','inactivas','todos'),[rows[1]]);
  assert.equal(filterLibraries(rows,'','activas','BASICO').length,0);
  assert.equal(active({activo:'0'}),false);
});
