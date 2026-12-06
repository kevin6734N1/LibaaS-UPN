const {test} = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync('WebContent/js/accesibilidad.js', 'utf8');
const tick = () => new Promise(resolve => setImmediate(resolve));

function pagina({local=null, bloqueado=false, selector=true, meta=true} = {}) {
  const elementos = new Map();
  const clases = new Set();
  const llamadas = [];
  let iniciar;
  let resolverGet;
  let guardado = local;
  function elemento(tag) {
    return {tag, children:[], listeners:{}, value:'ninguno',
      append(...nodes) {this.children.push(...nodes);},
      appendChild(node) {this.children.push(node);},
      addEventListener(evento, fn) {this.listeners[evento] = fn;}};
  }
  const body = elemento('body');
  body.classList = {add(c) {clases.add(c);}, remove(c) {clases.delete(c);}};
  body.appendChild = node => {
    function registrar(n) {if(n.id) elementos.set(n.id,n); n.children.forEach(registrar);}
    registrar(node);
    body.children.push(node);
  };
  if(selector) elementos.set('select-daltonismo',elemento('select'));
  const contexto = {window:{}, URL, URLSearchParams,
    document:{body, readyState:'loading', currentScript:{src:'http://localhost/MiApp/js/accesibilidad.js'},
      querySelector() {return meta ? {content:'/MiApp/demo-a/api/accesibilidad'} : null;},
      getElementById(id) {return elementos.get(id);}, createElement:elemento,
      addEventListener(evento, fn) {iniciar = fn;}},
    localStorage:{getItem() {if(bloqueado) throw new Error('Storage bloqueado'); return guardado;},
      setItem(_,valor) {if(bloqueado) throw new Error('Storage bloqueado'); guardado = valor;}},
    fetch(url, opciones) {
      llamadas.push({url,opciones});
      if(opciones) return Promise.resolve({ok:true});
      return new Promise(resolve => {resolverGet = data => resolve({ok:true,json:()=>Promise.resolve(data)});});
    }};
  vm.runInNewContext(source,contexto);
  iniciar();
  return {contexto, clases, llamadas, elementos, body,
    responder(data) {resolverGet(data);}, guardado:()=>guardado};
}

test('La ruta de accesibilidad conserva el contexto y slug de la tienda', () => {
  assert.equal(pagina().llamadas[0].url, '/MiApp/demo-a/api/accesibilidad');
  assert.equal(pagina({meta:false}).llamadas[0].url, 'http://localhost/MiApp/api/accesibilidad');
});
test('El selector funciona incluso con localStorage bloqueado', async () => {
  const p = pagina({bloqueado:true});
  p.elementos.get('select-daltonismo').listeners.change({target:{value:'protanopia'}});
  assert.ok(p.clases.has('modo-protanopia'));
  await tick();
  assert.equal(p.llamadas[1].opciones.body,'modo=protanopia');
});
test('Una respuesta GET atrasada no deshace la elección nueva', async () => {
  const p = pagina();
  p.contexto.window.LibaaSAccesibilidad.cambiarModo('tritanopia');
  p.responder({ok:true,modo:'ninguno',origen:'sesion'});
  await tick();
  assert.ok(p.clases.has('modo-tritanopia'));
  assert.equal(p.guardado(),'tritanopia');
});
test('El valor por defecto no borra el modo local y la preferencia de cuenta sí se carga', async () => {
  const p = pagina({local:'deuteranopia'});
  p.responder({ok:true,modo:'ninguno',origen:'defecto'});
  await tick();
  assert.ok(p.clases.has('modo-deuteranopia'));
  const cuenta = pagina({local:'deuteranopia'});
  cuenta.responder({ok:true,modo:'protanopia',origen:'cuenta'});
  await tick();
  assert.ok(cuenta.clases.has('modo-protanopia'));
  assert.equal(cuenta.guardado(),'protanopia');
});
test('Los cambios rápidos se guardan en orden y Normal elimina la adaptación', async () => {
  const p = pagina();
  p.contexto.window.LibaaSAccesibilidad.cambiarModo('protanopia');
  p.contexto.window.LibaaSAccesibilidad.cambiarModo('ninguno');
  await tick();
  assert.equal(p.clases.size,0);
  assert.deepEqual(p.llamadas.slice(1).map(c=>c.opciones.body),['modo=protanopia','modo=ninguno']);
  assert.ok(p.llamadas.slice(1).every(c=>c.opciones.keepalive));
});
test('Las páginas que no tenían selector reciben uno sin duplicar los existentes', () => {
  const p = pagina({selector:false});
  const select = p.elementos.get('select-daltonismo');
  assert.equal(select.children.length,4);
  assert.equal(p.body.children.length,1);
  assert.equal(pagina().body.children.length,0);
});
