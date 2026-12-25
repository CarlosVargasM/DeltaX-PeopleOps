import {parseGaussian} from './spatial-gaussian.mjs';
import {parseGeometry} from './spatial-import.mjs';
import {validateVision} from './spatial-vision.mjs';
import {associateGeometry} from './spatial-semantic.mjs';
// Accepted file extensions by asset role; there is no size ceiling.
export const ROLES=Object.freeze({gaussian:['ply'],geometry:['ply','obj'],photo:['png','jpg','jpeg','webp'],vision:['json'],registered:['json']});
export const MASTER='https://raw.githubusercontent.com/CarlosVargasM/DeltaX-MRV/main/engine/DeltaX-Master-Cooperatives.json';
export const GEOMETRIES=MASTER.replace('Cooperatives','Geometries');
const codes={SV:'SLV',PE:'PER',DO:'DOM',PA:'PAN'};
const fail=()=>{throw Error('Invalid twin or asset')};
const hashOk=s=>typeof s==='string'&&/^[a-f0-9]{64}$/.test(s);
const safeName=s=>typeof s==='string'&&s.length>0&&s.length<=180&&!/[\\/\x00-\x1f]/.test(s)&&s!=='.'&&s!=='..';
export function terrainLink(country){if(!Object.hasOwn(codes,country))fail();return 'https://carlosvargasm.github.io/DeltaX-Territory3D/?country='+codes[country]}
export function validateTwin(m){
 if(!m||m.schema!=='deltax-twin-v1'||typeof m.id!=='string'||!/^DX-[A-Z0-9-]{1,48}$/.test(m.id)||typeof m.name!=='string'||!m.name.trim()||m.name.length>120||!Object.hasOwn(codes,m.country)||!['synthetic-test','field-declared'].includes(m.source)||m.frame!=='local-unregistered'||!Array.isArray(m.assets)||!m.assets.length||m.assets.length>5)fail();
 if(m.territory_id!==null&&(typeof m.territory_id!=='string'||!new RegExp('^'+m.country+'-[A-Z0-9-]{1,40}$').test(m.territory_id)))fail();
 if(m.source==='synthetic-test'&&m.territory_id!==null)fail();
 const seen=new Set(),names=new Set(),assets=[];
 for(const a of m.assets){
 if(!a||!Object.hasOwn(ROLES,a.role)||seen.has(a.role)||!safeName(a.name)||names.has(a.name)||!hashOk(a.sha256)||!Number.isInteger(a.bytes)||a.bytes<1)fail();
 if(!ROLES[a.role].includes(a.name.toLowerCase().split('.').pop()))fail();
 if(a.role==='geometry'&&![1,.01,.001].includes(a.unit_m))fail();
 seen.add(a.role);names.add(a.name);assets.push({role:a.role,name:a.name,bytes:a.bytes,sha256:a.sha256,...(a.role==='geometry'?{unit_m:a.unit_m}:{})});
 }
 if(!seen.has('gaussian')&&!seen.has('geometry')&&!seen.has('registered'))fail();
 if((seen.has('photo')||seen.has('vision')||seen.has('registered'))&&!['photo','vision','registered'].every(k=>seen.has(k)))fail();
 return {schema:'deltax-twin-v1',id:m.id,name:m.name.trim(),country:m.country,territory_id:m.territory_id,source:m.source,frame:'local-unregistered',assets};
}
export async function sha256(buffer){return Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',buffer)),x=>x.toString(16).padStart(2,'0')).join('')}
export async function inspectTwin(manifest,files,photoSize){
 const twin=validateTwin(manifest),bytes={},summary={};if(Object.keys(files).length!==twin.assets.length)fail();
 for(const a of twin.assets){const f=files[a.role];if(!f||f.name!==a.name||f.size!==a.bytes)fail();const b=await f.arrayBuffer();if(await sha256(b)!==a.sha256)fail();bytes[a.role]=b;
 if(a.role==='gaussian')summary.gaussian=parseGaussian(b).count;
 if(a.role==='geometry'){const g=parseGeometry(new TextDecoder('utf-8',{fatal:true}).decode(b),a.name.toLowerCase().split('.').pop(),a.unit_m);summary.geometry={points:g.points.length,faces:g.faces.length}}
 }
 if(bytes.photo){const size=await photoSize(files.photo);if(!Number.isInteger(size.width)||!Number.isInteger(size.height)||size.width<1||size.height<1)fail();
 const decode=b=>JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(b)),hash=twin.assets.find(a=>a.role==='photo').sha256;
 const v=validateVision(decode(bytes.vision),hash,size.width,size.height),a=associateGeometry(decode(bytes.registered),hash,size.width,size.height,v.segments);
 if(a.source==='synthetic-test'&&twin.source!=='synthetic-test')fail();
 summary.semantic={points:a.points.length,counts:a.counts,ambiguous:a.ambiguous,unmatched:a.unmatched,source:a.source};
 }
 return {twin,summary};
}
export async function describeFiles(files,unit){const entries=[];for(const [role,f] of Object.entries(files)){if(!Object.hasOwn(ROLES,role)||!f||f.size<1)fail();entries.push({role,name:f.name,bytes:f.size,sha256:await sha256(await f.arrayBuffer()),...(role==='geometry'?{unit_m:unit}:{})})}return entries}
