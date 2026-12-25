import {parseCO2,summarizeCO2} from './sensors.mjs';
const q=id=>document.getElementById(id),ns='http://www.w3.org/2000/svg';let rows=[],failed=false;
const T={es:{title:'Sensores ambientales · CO₂',notice:'Importación local del CSV exportado por DeltaX CO₂. Concentración puntual, no emisiones ni créditos. No se guardan ni transmiten lecturas.',file:'Seleccionar archivo DeltaX_mediciones.csv',clear:'Limpiar lecturas',empty:'Sin mediciones cargadas.',error:'Archivo inválido o formato incompatible.',loaded:'Archivo importado; procedencia indicada por el archivo, no verificada.',labels:['Última lectura','Promedio de muestras','Mínimo','Máximo','Registros'],chart:'Evolución temporal de CO₂',detail:'Última fuente declarada'},en:{title:'Environmental sensors · CO₂',notice:'Local import of the CSV exported by DeltaX CO₂. Point concentration, not emissions or credits. Readings are neither stored nor transmitted.',file:'Select DeltaX_mediciones.csv',clear:'Clear readings',empty:'No readings loaded.',error:'Invalid file or unsupported format.',loaded:'File imported; declared source is not independently verified.',labels:['Latest reading','Sample mean','Minimum','Maximum','Records'],chart:'CO₂ over time',detail:'Latest declared source'}};
function svg(tag,attrs){const e=document.createElementNS(ns,tag);for(const [k,v] of Object.entries(attrs))e.setAttribute(k,v);return e}
function render(){
 const lang=document.documentElement.lang==='es'?'es':'en',t=T[lang];for(const [id,k] of [['sensor-title','title'],['sensor-notice','notice'],['sensor-file-label','file'],['sensor-clear','clear']])q(id).textContent=t[k];
 q('sensor-status').textContent=failed?t.error:rows.length?t.loaded:t.empty;
 q('sensor-stats').replaceChildren();q('sensor-chart').replaceChildren();q('sensor-detail').textContent='';q('sensor-chart').setAttribute('aria-label',t.chart);
 if(!rows.length)return;
 const s=summarizeCO2(rows);const fmt=x=>x.toLocaleString(lang==='es'?'es-CL':'en-US',{maximumFractionDigits:1});[s.last,s.mean,s.min,s.max,s.count].forEach((v,i)=>{const d=document.createElement('div');d.className='stat';const b=document.createElement('strong');b.textContent=fmt(v)+(i===4?'':' ppm');d.append(b,document.createTextNode(t.labels[i]));q('sensor-stats').append(d)});
 const chart=q('sensor-chart'),t0=rows[0].time,dt=Math.max(1,rows.at(-1).time-t0),dy=Math.max(1,s.max-s.min),X=r=>40+580*(r.time-t0)/dt,Y=r=>185-145*(r.ppm-s.min)/dy;
 chart.append(svg('path',{d:'M40 25V190H620',stroke:'#7893a3',fill:'none'}));
 if(rows.length>1)chart.append(svg('polyline',{points:rows.map(r=>X(r)+','+Y(r)).join(' '),stroke:'#80ddd0','stroke-width':2,fill:'none'}));else chart.append(svg('circle',{cx:X(rows[0]),cy:Y(rows[0]),r:5,fill:'#80ddd0'}));
 for(const [v,y] of [[s.max,30],[s.min,190]]){const e=svg('text',{x:5,y,fill:'#e4eef3','font-size':10});e.textContent=fmt(v);chart.append(e)}
 const last=rows.at(-1);q('sensor-detail').textContent=t.detail+': '+last.source+' · '+new Date(last.time).toISOString();
}
q('sensor-file').onchange=async()=>{rows=[];failed=false;try{const f=q('sensor-file').files[0];if(!f)throw Error();rows=parseCO2(await f.text())}catch{failed=true}render()};
q('sensor-clear').onclick=()=>{rows=[];failed=false;q('sensor-file').value='';render()};document.addEventListener('peopleops-language',render);render();
