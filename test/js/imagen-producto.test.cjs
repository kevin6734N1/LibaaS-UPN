const {test} = require('node:test');
const assert = require('node:assert/strict');
const {preparar, detectarFormato} = require('../../WebContent/js/imagen-producto.js');

const png = Uint8Array.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
const jpeg = Uint8Array.from([0xff, 0xd8, 0xff, 0xe0]);
const avif = Uint8Array.from([0, 0, 0, 24, ...Buffer.from('ftypavif'), 0, 0, 0, 0, ...Buffer.from('avifmif1')]);

test('Reconoce el AVIF que tiene nombre PNG y los otros formatos por su contenido', () => {
  assert.equal(detectarFormato(avif), 'avif');
  assert.equal(detectarFormato(png), 'png');
  assert.equal(detectarFormato(jpeg), 'jpeg');
  assert.equal(detectarFormato(Buffer.from('RIFF0000WEBP')), 'webp');
  assert.equal(detectarFormato(Buffer.from('<html>')), null);
  assert.equal(detectarFormato(new Uint8Array()), null);
});

test('Corrige la extensión y MIME sin alterar los bytes de un PNG/JPEG', async () => {
  const imagen = await preparar(new File([jpeg], 'foto.png', {type:'image/png'}));
  assert.equal(imagen.archivo.name, 'foto.jpg');
  assert.equal(imagen.archivo.type, 'image/jpeg');
  assert.deepEqual(new Uint8Array(await imagen.archivo.arrayBuffer()), jpeg);
  assert.equal(imagen.convertido, false);
  const pngReal = await preparar(new File([png], 'foto.JPG'));
  assert.equal(pngReal.archivo.name, 'foto.png');
});

test('Rechaza archivos vacíos, contenido desconocido y más de 5 MB', async () => {
  await assert.rejects(preparar(new File([], 'foto.png')), /vacía/);
  await assert.rejects(preparar(new File(['<html>'], 'foto.png')), /no es una imagen/);
  await assert.rejects(preparar(new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'foto.png')), /5 MB/);
});

test('Convierte un AVIF mal nombrado a PNG y libera el bitmap', async () => {
  const antiguoBitmap = global.createImageBitmap;
  const antiguoDocument = global.document;
  let cerrado = false;
  let canvas;
  global.createImageBitmap = async blob => {
    assert.equal(blob.type, 'image/avif');
    return {width:300, height:500, close() {cerrado = true;}};
  };
  global.document = {createElement(tag) {
    assert.equal(tag, 'canvas');
    canvas = {getContext() {return {drawImage() {}};}, toBlob(callback, mime) {
      assert.equal(mime, 'image/png');
      callback(new Blob([png], {type:mime}));
    }};
    return canvas;
  }};
  try {
    const imagen = await preparar(new File([avif], 'CAJA-COLORES-LARGOS-X-12.png', {type:'image/png'}));
    assert.equal(imagen.convertido, true);
    assert.equal(imagen.formatoOriginal, 'avif');
    assert.equal(imagen.archivo.type, 'image/png');
    assert.equal(detectarFormato(new Uint8Array(await imagen.archivo.arrayBuffer())), 'png');
    assert.equal(canvas.width, 300);
    assert.equal(canvas.height, 500);
    assert.equal(cerrado, true);
  } finally {
    global.createImageBitmap = antiguoBitmap;
    global.document = antiguoDocument;
  }
});

test('Informa si el navegador no puede decodificar el AVIF', async () => {
  const anterior = global.createImageBitmap;
  global.createImageBitmap = async () => {throw new Error('Imagen inválida');};
  try {
    await assert.rejects(preparar(new File([avif], 'foto.png')), /Exporta el archivo como PNG o JPG/);
  } finally {global.createImageBitmap = anterior;}
});

test('Rechaza dimensiones excesivas y un PNG convertido mayor de 5 MB', async () => {
  const anteriorBitmap = global.createImageBitmap;
  const anteriorDocument = global.document;
  let cerrado = 0;
  global.createImageBitmap = async () => ({width:10000, height:10000, close() {cerrado++;}});
  try {
    await assert.rejects(preparar(new File([avif], 'foto.png')), /20 megapíxeles/);
    assert.equal(cerrado, 1);
    global.createImageBitmap = async () => ({width:300, height:500, close() {cerrado++;}});
    global.document = {createElement() {return {
      getContext() {return {drawImage() {}};},
      toBlob(callback) {callback(new Blob([new Uint8Array(5 * 1024 * 1024 + 1)]));}
    };}};
    await assert.rejects(preparar(new File([avif], 'foto.png')), /convertida supera 5 MB/);
    assert.equal(cerrado, 2);
  } finally {
    global.createImageBitmap = anteriorBitmap;
    global.document = anteriorDocument;
  }
});
