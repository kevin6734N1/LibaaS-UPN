/* Normaliza imágenes del catálogo antes de enviarlas al servidor. */
(function (root) {
  'use strict';
  const MAX_BYTES = 5 * 1024 * 1024;
  const MAX_PIXELES = 20 * 1000 * 1000;

  function detectarFormato(bytes) {
    const empieza = firma => firma.every((byte, i) => bytes[i] === byte);
    const texto = (inicio, fin) => String.fromCharCode(...bytes.slice(inicio, fin));
    if (empieza([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a])) return 'png';
    if (empieza([0xff, 0xd8, 0xff])) return 'jpeg';
    if (texto(0, 4) === 'RIFF' && texto(8, 12) === 'WEBP') return 'webp';
    if (texto(4, 8) === 'ftyp' && bytes.length >= 16) {
      const largo = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength).getUint32(0);
      for (let i = 8; i + 4 <= Math.min(largo, bytes.length); i += 4) {
        if (i === 12) continue; // Versión menor, no una marca de formato.
        if (['avif', 'avis'].includes(texto(i, i + 4))) return 'avif';
      }
    }
    return null;
  }

  async function preparar(file) {
    if (!file || file.size === 0) throw new Error('La imagen está vacía.');
    if (file.size > MAX_BYTES) throw new Error('Selecciona una imagen de hasta 5 MB.');
    const formato = detectarFormato(new Uint8Array(await file.slice(0, 512).arrayBuffer()));
    if (!formato) throw new Error('El archivo no es una imagen JPG, PNG, WebP o AVIF válida.');
    const base = file.name.replace(/\.[^.]*$/, '') || 'producto';
    const extension = formato === 'jpeg' ? 'jpg' : formato;
    if (formato === 'png' || formato === 'jpeg') {
      return {archivo: new File([file], base + '.' + extension, {type: 'image/' + formato}), convertido: false};
    }

    let bitmap;
    try {
      bitmap = await createImageBitmap(new Blob([file], {type: 'image/' + formato}));
    } catch (_) {
      throw new Error('No se pudo abrir la imagen ' + formato.toUpperCase() + '. Exporta el archivo como PNG o JPG e inténtalo otra vez.');
    }
    try {
      if (bitmap.width * bitmap.height > MAX_PIXELES) {
        throw new Error('La imagen es demasiado grande. Usa una imagen de hasta 20 megapíxeles.');
      }
      const canvas = document.createElement('canvas');
      canvas.width = bitmap.width;
      canvas.height = bitmap.height;
      canvas.getContext('2d').drawImage(bitmap, 0, 0);
      const png = await new Promise(resolve => canvas.toBlob(resolve, 'image/png'));
      if (!png) throw new Error('No se pudo convertir la imagen a PNG.');
      if (png.size > MAX_BYTES) throw new Error('La imagen convertida supera 5 MB. Reduce su tamaño e inténtalo otra vez.');
      return {archivo: new File([png], base + '.png', {type: 'image/png'}), convertido: true, formatoOriginal: formato};
    } finally {
      bitmap.close();
    }
  }

  const api = {preparar, detectarFormato};
  root.ImagenProducto = api;
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
})(globalThis);
