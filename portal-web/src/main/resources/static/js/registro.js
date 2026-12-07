/*
 * Registro: medidor de seguridad de la contraseña y lista de requisitos en vivo.
 * Es solo una ayuda visual: la validación real la hacen el portal y usuarios-service.
 */
(function () {
  'use strict';
  var clave = document.getElementById('password');
  if (!clave) { return; }
  var barra = document.querySelector('.medidor > span');
  var texto = document.querySelector('.medidor-texto');
  var requisitos = {
    largo: document.querySelector('[data-req="largo"]'),
    letra: document.querySelector('[data-req="letra"]'),
    numero: document.querySelector('[data-req="numero"]')
  };

  function evaluar() {
    var v = clave.value;
    var cumple = { largo: v.length >= 8, letra: /[A-Za-z]/.test(v), numero: /\d/.test(v) };
    Object.keys(cumple).forEach(function (k) { requisitos[k].classList.toggle('cumple', cumple[k]); });

    var puntos = 0;
    if (cumple.largo) { puntos++; }
    if (cumple.letra && cumple.numero) { puntos++; }
    if (v.length >= 12) { puntos++; }
    if (/[^A-Za-z0-9]/.test(v) && /[A-Z]/.test(v) && /[a-z]/.test(v)) { puntos++; }
    if (!v) { puntos = 0; }

    var niveles = [
      { ancho: '0%',   color: '#ef4444', texto: '' },
      { ancho: '25%',  color: '#ef4444', texto: 'Muy débil' },
      { ancho: '50%',  color: '#f59e0b', texto: 'Aceptable' },
      { ancho: '75%',  color: '#84cc16', texto: 'Buena' },
      { ancho: '100%', color: '#22c55e', texto: 'Muy segura' }
    ];
    var nivel = niveles[puntos];
    barra.style.width = nivel.ancho;
    barra.style.background = nivel.color;
    texto.textContent = nivel.texto;
  }
  clave.addEventListener('input', evaluar);
  evaluar();
})();
