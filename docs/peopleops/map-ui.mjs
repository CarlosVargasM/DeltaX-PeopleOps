import {readLayer,plotLayer} from './offline-geo.mjs';
import {visibleFeature} from './night.mjs';
import {nightOptions} from './night-ui.mjs';
const q=id=>document.getElementById(id),ns='http://www.w3.org/2000/svg';
const demo={type:'FeatureCollection',features:[
{type:'Feature',properties:{id:'DEMO-PARCEL',kind:'parcel'},geometry:{type:'Polygon',coordinates:[[[0,0],[.008,0],[.008,.005],[0,.005],[0,0]]]}},
{type:'Feature',properties:{id:'DEMO-ROAD',kind:'road'},geometry:{type:'LineString',coordinates:[[0,-.002],[.004,.002],[.009,.006]]}},
{type:'Feature',properties:{id:'DEMO-WATER',kind:'water'},geometry:{type:'Point',coordinates:[.004,.002]}},
{type:'Feature',properties:{id:'DEMO-CLINIC',kind:'clinic'},geometry:{type:'Point',coordinates:[.007,.004]}}]};
let layer=demo,imported=false,imageUrl=null,error=false;
const colors={road:'#f5b34d',path:'#f5b34d',bridge:'#ddd',parcel:'#53b69e',water:'#45bdf2',clinic:'#f0b1ca',food:'#ffd16a',shelter:'#b8a1ee',community:'#92d0bf'};
function elem(tag,attrs){const e=document.createElementNS(ns,tag);for(const [k,v] of Object.entries(attrs))e.setAttribute(k,v);return e}
function render(){const es=document.documentElement.lang==='es';q('map-title').textContent=es?'Infraestructura rural':'Rural infrastructure';q('map-notice').textContent=es?'Vista esquemática local, sin mapa base. Carga solo capas autorizadas de infraestructura pública; no cargar ubicaciones personales.':'Local schematic, no basemap. Load only authorized public infrastructure layers; no personal locations.';
q('layer-label').textContent=es?'Cargar GeoJSON autorizado':'Load authorized GeoJSON';q('image-label').textContent=es?'Imagen satelital autorizada (referencia separada, no georreferenciada)':'Authorized satellite image (separate unregistered reference)';q('reset-layer').textContent=es?'Restaurar capa sintética':'Restore synthetic layer';
q('map-status').textContent=error?(es?'Archivo no válido o no compatible.':'Invalid or unsupported file.'):(imported?(es?'Capa local suministrada por el usuario; procedencia no verificada.':'User-supplied local layer; provenance not verified.'):(es?'Geometría sintética en 0°, 0°; no corresponde a San Carlos Dos.':'Synthetic geometry at 0°, 0°; not San Carlos Dos.'));
const pref=nightOptions(),size=pref.symbol/100;
const svg=q('map');svg.replaceChildren();svg.setAttribute('aria-label',es?'Esquema de infraestructura':'Infrastructure schematic');
for(const f of plotLayer(layer)){if(!visibleFeature(f.kind,pref))continue;const contrast=pref.style==='toner-dark';const color=contrast?(f.kind==='road'?'#ffffff':f.kind==='path'?'#ffde70':colors[f.kind]||'#fff'):colors[f.kind]||'#fff';let x,y;
if(f.type==='Point'){[x,y]=f.points;svg.append(elem('circle',{cx:x,cy:y,r:8*size,fill:color,stroke:'#fff'}))}
else if(f.type==='LineString'){svg.append(elem('polyline',{points:f.points.map(p=>p.join(',')).join(' '),fill:'none',stroke:color,'stroke-width':(contrast?5:3)}));[x,y]=f.points[0]}
else{svg.append(elem('path',{d:f.points.map(r=>'M '+r.map(p=>p.join(',')).join(' L ')+' Z').join(' '),fill:color,'fill-opacity':.24,stroke:color,'fill-rule':'evenodd','stroke-width':2}));[x,y]=f.points[0][0]}
const text=elem('text',{x:Math.min(x+9,650),y:Math.max(y-10,15),fill:'#edf6fa','font-size':12*size});text.textContent=f.id;svg.append(text);
}}
q('layer-file').onchange=async()=>{try{const f=q('layer-file').files[0];if(!f)throw Error();const next=readLayer(JSON.parse(await f.text()));plotLayer(next);layer=next;imported=true;error=false}catch{error=true}render()};
const image=document.createElement('img');image.alt='Local reference image';image.hidden=true;q('image-file').after(image);image.className='reference-image';
q('image-file').onchange=()=>{if(imageUrl)URL.revokeObjectURL(imageUrl);imageUrl=null;image.hidden=true;const f=q('image-file').files[0];if(!f||!['image/png','image/jpeg'].includes(f.type)){error=true;render();return}imageUrl=URL.createObjectURL(f);image.src=imageUrl;image.hidden=false;error=false;render()};
q('reset-layer').onclick=()=>{layer=demo;imported=false;error=false;q('layer-file').value='';q('image-file').value='';if(imageUrl)URL.revokeObjectURL(imageUrl);imageUrl=null;image.hidden=true;image.removeAttribute('src');render()};
document.addEventListener('peopleops-language',render);document.addEventListener('peopleops-night',render);render();
