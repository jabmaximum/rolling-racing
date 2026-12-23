/*
 * Each track has its own artwork map. New PNGs can be added in art/goldstone/ and
 * art/suora/ and named here without changing the race engine. Supported track art
 * includes sfondo, asfalto, auto_gialla, auto_rossa, auto_blu, auto_verde, tribuna,
 * pubblico and torre. An absent asset uses the corresponding built-in pixel art.
 * Common race objects are supplied by Ponza.
 */
window.ROLLING_ART={
  ponza:Object.fromEntries(['sfondo','asfalto','auto_gialla','auto_rossa','auto_blu','auto_verde','tribuna','pubblico','mucca','pecora','gabbiano','olio','tanica','gomme','torre'].map(name=>[name,'art/ponza/'+name+'.png'])),
  goldstone:{},
  suora:{}
};
