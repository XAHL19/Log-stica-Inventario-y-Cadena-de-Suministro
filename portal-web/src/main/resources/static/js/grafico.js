/*
 * Gráfico combinado (barras + áreas suavizadas + líneas) dibujado en SVG, sin librerías externas:
 * así el portal funciona sin conexión a internet y el código se puede leer completo.
 *
 * Uso: un contenedor con los datos en JSON dentro del atributo data-grafico
 *
 *   <div class="grafico" data-grafico='{
 *       "etiquetas": ["Ene","Feb","Mar"],
 *       "tituloEje": "Unidades",
 *       "vacio": "Todavía no hay datos",
 *       "series": [
 *         {"nombre":"Entradas","tipo":"barra","valores":[10,20,15]},
 *         {"nombre":"Salidas","tipo":"area","valores":[5,12,9]},
 *         {"nombre":"Transferencias","tipo":"linea","valores":[1,3,2]}
 *       ]}'></div>
 *
 * Tipos de serie: "barra", "area" (línea suave con relleno) y "linea" (línea suave con puntos).
 * Al pasar el ratón (o el dedo) se muestra una guía vertical y un recuadro con los valores del periodo.
 */
(function () {
  'use strict';

  var NS = 'http://www.w3.org/2000/svg';
  var COLORES = ['#5b4de6', '#9a90f2', '#19a98f', '#e0a000'];
  var sinMovimiento = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  var contador = 0;

  function svg(nombre, atributos, padre) {
    var nodo = document.createElementNS(NS, nombre);
    Object.keys(atributos || {}).forEach(function (k) { nodo.setAttribute(k, atributos[k]); });
    if (padre) { padre.appendChild(nodo); }
    return nodo;
  }

  /** Escala "bonita": el máximo del eje y el paso entre líneas (por ejemplo 0, 25, 50, 75, 100). */
  function escala(max) {
    if (!(max > 0)) { return { max: 4, paso: 1 }; }
    var bruto = max / 4;
    var potencia = Math.pow(10, Math.floor(Math.log10(bruto)));
    var f = bruto / potencia;
    var paso = (f <= 1 ? 1 : f <= 2 ? 2 : f <= 2.5 ? 2.5 : f <= 5 ? 5 : 10) * potencia;
    return { max: Math.ceil(max / paso - 1e-9) * paso, paso: paso };
  }

  /** Une los puntos con una curva suave (Catmull-Rom convertida a curvas de Bézier). */
  function curva(p) {
    if (p.length === 0) { return ''; }
    var d = 'M' + p[0].x.toFixed(1) + ',' + p[0].y.toFixed(1);
    for (var i = 0; i < p.length - 1; i++) {
      var a = p[i - 1] || p[i], b = p[i], c = p[i + 1], e = p[i + 2] || c;
      d += ' C' + (b.x + (c.x - a.x) / 6).toFixed(1) + ',' + (b.y + (c.y - a.y) / 6).toFixed(1) +
           ' ' + (c.x - (e.x - b.x) / 6).toFixed(1) + ',' + (c.y - (e.y - b.y) / 6).toFixed(1) +
           ' ' + c.x.toFixed(1) + ',' + c.y.toFixed(1);
    }
    return d;
  }

  function dibujar(contenedor, animar) {
    var datos;
    try { datos = JSON.parse(contenedor.getAttribute('data-grafico')); } catch (e) { return; }
    var etiquetas = datos.etiquetas || [];
    var series = datos.series || [];
    var n = etiquetas.length;
    contenedor.textContent = '';

    var hayDatos = n > 0 && series.some(function (s) { return (s.valores || []).some(function (v) { return v > 0; }); });
    if (!hayDatos) {
      var vacio = document.createElement('div');
      vacio.className = 'grafico-vacio';
      vacio.textContent = datos.vacio || 'Todavía no hay datos para graficar.';
      contenedor.appendChild(vacio);
      return;
    }

    var id = 'g' + (++contador);
    var colores = datos.colores || COLORES;
    var formato = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 2 });
    var compacto = new Intl.NumberFormat('es-CO', { notation: 'compact', maximumFractionDigits: 1 });
    var prefijo = datos.prefijo || '';

    // Leyenda
    var leyenda = document.createElement('div');
    leyenda.className = 'grafico-leyenda';
    series.forEach(function (s, k) {
      var item = document.createElement('span');
      var muestra = document.createElement('i');
      muestra.style.background = colores[k % colores.length];
      item.appendChild(muestra);
      item.appendChild(document.createTextNode(s.nombre));
      leyenda.appendChild(item);
    });
    contenedor.appendChild(leyenda);

    var lienzo = document.createElement('div');
    lienzo.className = 'grafico-lienzo';
    contenedor.appendChild(lienzo);

    // Medidas
    var ancho = Math.max(320, lienzo.clientWidth || contenedor.clientWidth);
    var alto = Math.round(Math.min(380, Math.max(250, ancho * 0.34)));
    var m = { arriba: 14, derecha: 16, abajo: 36, izquierda: datos.tituloEje ? 64 : 50 };
    var areaAncho = ancho - m.izquierda - m.derecha;
    var areaAlto = alto - m.arriba - m.abajo;
    var banda = areaAncho / n;

    var maximo = 0;
    series.forEach(function (s) { (s.valores || []).forEach(function (v) { maximo = Math.max(maximo, v || 0); }); });
    var eje = escala(maximo);
    function y(v) { return m.arriba + areaAlto - (v / eje.max) * areaAlto; }
    function x(i) { return m.izquierda + banda * (i + 0.5); }
    var base = y(0);

    var lamina = svg('svg', { viewBox: '0 0 ' + ancho + ' ' + alto, width: ancho, height: alto, role: 'img',
      'aria-label': 'Gráfico de ' + series.map(function (s) { return s.nombre; }).join(', ') + ' por periodo' }, lienzo);

    // Degradados de cada serie
    var defs = svg('defs', {}, lamina);
    series.forEach(function (s, k) {
      var color = colores[k % colores.length];
      var vertical = svg('linearGradient', { id: id + '-g' + k, x1: 0, y1: 0, x2: 0, y2: 1 }, defs);
      svg('stop', { offset: '0%', 'stop-color': color, 'stop-opacity': s.tipo === 'barra' ? 0.5 : 0.42 }, vertical);
      svg('stop', { offset: '100%', 'stop-color': color, 'stop-opacity': 0.03 }, vertical);
    });

    // Rejilla y eje vertical
    var rejilla = svg('g', { 'class': 'g-rejilla' }, lamina);
    var ejeY = svg('g', { 'class': 'g-eje' }, lamina);
    for (var v = 0; v <= eje.max + eje.paso / 1000; v += eje.paso) {
      svg('line', { x1: m.izquierda, x2: ancho - m.derecha, y1: y(v), y2: y(v) }, rejilla);
      var marca = svg('text', { x: m.izquierda - 12, y: y(v) + 4, 'text-anchor': 'end' }, ejeY);
      marca.textContent = compacto.format(v);
    }
    if (datos.tituloEje) {
      var titulo = svg('text', { 'class': 'titulo-eje', x: 0, y: 0, 'text-anchor': 'middle',
        transform: 'translate(16 ' + (m.arriba + areaAlto / 2) + ') rotate(-90)' }, ejeY);
      titulo.textContent = datos.tituloEje;
    }
    var ejeX = svg('g', { 'class': 'g-eje' }, lamina);
    etiquetas.forEach(function (texto, i) {
      var t = svg('text', { x: x(i), y: alto - 10, 'text-anchor': 'middle' }, ejeX);
      t.textContent = texto;
    });

    // Barras (van detrás)
    var barras = series.filter(function (s) { return s.tipo === 'barra'; });
    var grupo = Math.min(banda * 0.62, 56 * barras.length);
    barras.forEach(function (s, b) {
      var k = series.indexOf(s);
      var anchoBarra = grupo / barras.length;
      (s.valores || []).forEach(function (valor, i) {
        var alturaBarra = Math.max(0, base - y(valor || 0));
        if (alturaBarra <= 0) { return; }
        var r = svg('rect', {
          'class': 'g-barra', x: x(i) - grupo / 2 + b * anchoBarra + 2, y: y(valor), width: Math.max(4, anchoBarra - 4),
          height: alturaBarra, rx: 4, fill: 'url(#' + id + '-g' + k + ')', stroke: colores[k % colores.length]
        }, lamina);
        if (animar && !sinMovimiento) { r.style.animationDelay = (i * 35) + 'ms'; } else { r.style.animation = 'none'; }
      });
    });

    // Áreas y líneas suaves
    var puntosPorSerie = [];
    series.forEach(function (s, k) {
      if (s.tipo === 'barra') { puntosPorSerie.push(null); return; }
      var color = colores[k % colores.length];
      var puntos = (s.valores || []).map(function (valor, i) { return { x: x(i), y: y(valor || 0) }; });
      puntosPorSerie.push(puntos);
      var trazo = curva(puntos);
      if (s.tipo === 'area') {
        svg('path', { 'class': 'g-area', d: trazo + ' L' + puntos[puntos.length - 1].x.toFixed(1) + ',' + base +
          ' L' + puntos[0].x.toFixed(1) + ',' + base + ' Z', fill: 'url(#' + id + '-g' + k + ')' }, lamina);
      }
      var linea = svg('path', { 'class': 'g-linea', d: trazo, stroke: color }, lamina);
      if (animar && !sinMovimiento && linea.getTotalLength) {
        var largo = linea.getTotalLength();
        linea.animate([{ strokeDasharray: largo, strokeDashoffset: largo }, { strokeDasharray: largo, strokeDashoffset: 0 }],
                      { duration: 1000, easing: 'cubic-bezier(.2,.8,.2,1)' });
      }
      puntos.forEach(function (p) {
        var punto = svg('circle', { 'class': 'g-punto', cx: p.x, cy: p.y, r: 4.5, stroke: color }, lamina);
        if (!animar) { punto.style.animation = 'none'; punto.style.opacity = 1; }
      });
    });

    // Guía vertical, etiqueta del periodo y recuadro con valores
    var guia = svg('line', { 'class': 'g-guia', y1: m.arriba, y2: base }, lamina);
    var pastilla = svg('g', { 'class': 'g-etiqueta-x' }, lamina);
    var fondoPastilla = svg('rect', { y: base + 6, height: 24, rx: 5 }, pastilla);
    var textoPastilla = svg('text', { y: base + 22 }, pastilla);
    var recuadro = document.createElement('div');
    recuadro.className = 'g-tip';
    lienzo.appendChild(recuadro);
    var circulos = lamina.querySelectorAll('.g-punto');

    var capa = svg('rect', { x: m.izquierda, y: m.arriba, width: areaAncho, height: areaAlto, fill: 'transparent' }, lamina);
    function mostrar(i) {
      var cx = x(i);
      guia.setAttribute('x1', cx); guia.setAttribute('x2', cx); guia.style.opacity = 1;
      var w = Math.max(40, String(etiquetas[i]).length * 7.4 + 18);
      fondoPastilla.setAttribute('x', cx - w / 2); fondoPastilla.setAttribute('width', w);
      textoPastilla.setAttribute('x', cx); textoPastilla.textContent = etiquetas[i];
      pastilla.style.opacity = 1;

      recuadro.textContent = '';
      var cab = document.createElement('div'); cab.className = 'cab'; cab.textContent = etiquetas[i];
      recuadro.appendChild(cab);
      series.forEach(function (s, k) {
        var fila = document.createElement('div'); fila.className = 'fila';
        var punto = document.createElement('i'); punto.style.background = colores[k % colores.length];
        var nombre = document.createElement('span'); nombre.textContent = s.nombre + ':';
        var cifra = document.createElement('b'); cifra.textContent = prefijo + formato.format((s.valores || [])[i] || 0);
        fila.appendChild(punto); fila.appendChild(nombre); fila.appendChild(cifra);
        recuadro.appendChild(fila);
      });
      var anchoRecuadro = recuadro.offsetWidth || 190;
      var izquierda = cx + 16;
      if (izquierda + anchoRecuadro > ancho - 6) { izquierda = cx - anchoRecuadro - 16; }
      recuadro.style.transform = 'translate(' + Math.max(6, izquierda) + 'px,' + (m.arriba + 10) + 'px)';
      recuadro.classList.add('visible');

      // Los círculos están en orden: serie por serie, un punto por periodo; el del periodo activo se agranda.
      Array.prototype.forEach.call(circulos, function (c, j) {
        c.setAttribute('r', j % n === i ? 6.5 : 4.5);
      });
    }
    function ocultar() {
      guia.style.opacity = 0; pastilla.style.opacity = 0; recuadro.classList.remove('visible');
      Array.prototype.forEach.call(circulos, function (c) { c.setAttribute('r', 4.5); });
    }
    function indiceDe(evento) {
      var caja = lamina.getBoundingClientRect();
      var px = (evento.clientX - caja.left) * (ancho / caja.width);
      return Math.min(n - 1, Math.max(0, Math.floor((px - m.izquierda) / banda)));
    }
    capa.addEventListener('pointermove', function (e) { mostrar(indiceDe(e)); });
    capa.addEventListener('pointerdown', function (e) { mostrar(indiceDe(e)); });
    capa.addEventListener('pointerleave', ocultar);
  }

  function iniciar(contenedor) {
    dibujar(contenedor, true);
    // Si cambia el ancho (girar el celular, abrir el menú) se vuelve a dibujar, sin repetir la animación.
    if (window.ResizeObserver) {
      var ultimoAncho = contenedor.clientWidth;
      var pendiente = 0;
      new ResizeObserver(function () {
        if (Math.abs(contenedor.clientWidth - ultimoAncho) < 8) { return; }
        ultimoAncho = contenedor.clientWidth;
        cancelAnimationFrame(pendiente);
        pendiente = requestAnimationFrame(function () { dibujar(contenedor, false); });
      }).observe(contenedor);
    }
  }

  Array.prototype.forEach.call(document.querySelectorAll('.grafico[data-grafico]'), iniciar);
})();
