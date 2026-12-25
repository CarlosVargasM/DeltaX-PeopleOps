// Regression: record, vertex, point, prompt and event ceilings must not return.
import test from 'node:test';import assert from 'node:assert/strict';
import {readLayer,validateDemoHistory} from '../docs/peopleops/offline-geo.mjs';
import {parseCO2} from '../docs/peopleops/sensors.mjs';
import {parseEnvironmental,associateEnvironmental} from '../docs/peopleops/spatial-environment.mjs';
import {associateGeometry} from '../docs/peopleops/spatial-semantic.mjs';
import {validateVision} from '../docs/peopleops/spatial-vision.mjs';
import {fitSimilarity,localFrame} from '../docs/peopleops/spatial-georef.mjs';
import {prepareTerritorialAR} from '../docs/peopleops/spatial-territorial-ar.mjs';
import {restoreIncidents} from '../docs/peopleops/incidents.mjs';
import {validateTwin} from '../docs/peopleops/spatial-twin.mjs';
import {validateMission} from '../docs/peopleops/field-hunt.mjs';
import {normalizeClients} from '../server/auth.mjs';
import {createEventStore} from '../server/events.mjs';
const range=n=>Array.from({length:n},(_,i)=>i),hash='a'.repeat(64);
test('offline layers keep more than 2,000 features and 100,000 vertices',()=>{
 const points=range(2500).map(i=>({type:'Feature',properties:{id:'W-'+i,kind:'water'},geometry:{type:'Point',coordinates:[-88+i*1e-5,13]}}));
 assert.equal(readLayer({type:'FeatureCollection',features:points}).features.length,2500);
 const line={type:'Feature',properties:{id:'R-1',kind:'road'},geometry:{type:'LineString',coordinates:range(120000).map(i=>[-88+i*1e-6,13])}};
 assert.equal(readLayer({type:'FeatureCollection',features:[line]}).features[0].geometry.coordinates.length,120000);
});
test('histories longer than 1,000 events',()=>{
 const demo=[{kind:'person',payload:{personId:'DEMO-V1',role:'volunteer'}},{kind:'request',payload:{requestId:'DEMO-R1',country:'SV',need:'water',priority:'urgent'}}];
 const history=range(1100).map(i=>({id:'DEMO-E'+(i+1),...(demo[i]??{kind:i%2?'release':'assign',payload:{requestId:'DEMO-R1',personId:'DEMO-V1'}})}));
 assert.equal(validateDemoHistory(history).length,1100);
 const incidents=range(1100).map(i=>({id:'DEMO-I-E'+(i+1),kind:'report',payload:{incidentId:'DEMO-I'+(i+1),country:'PA',category:'flood',priority:'urgent'}}));
 assert.equal(restoreIncidents(incidents).events.length,1100);
});
test('CO2 series longer than 10,000 readings',()=>{
 const start=Date.UTC(2026,0,1),rows=range(10500).map(i=>new Date(start+i*60000).toISOString()+',420,,MANUAL,');
 assert.equal(parseCO2(['timestamp,co2_ppm,co2_mass_kg,source,cooperative_id',...rows].join(String.fromCharCode(10))).length,10500);
});
test('environmental layer over 1,000 polygons and 10,000 points',()=>{
 const time='2026-03-11T16:29:38.085000Z',feature=i=>({type:'Feature',id:'p'+i,geometry:{type:'Polygon',coordinates:[[[i*.01,0],[i*.01+.005,0],[i*.01+.005,1],[i*.01,1],[i*.01,0]]]},properties:{value:i/1200,unit:'1',observed_at:time,quality:'accepted',coverage:1,source:'test',record_id:'p'+i}});
 const layer=parseEnvironmental({type:'FeatureCollection',deltax:{schema:'deltax-environment-v1',source:'synthetic-test',indicator:'NDVI'},features:range(1200).map(feature)},'numeric','NDVI','synthetic-test');
 const points={type:'FeatureCollection',deltax:{source:'synthetic-test',asset_sha256:hash},features:range(10500).map(i=>({type:'Feature',geometry:{type:'Point',coordinates:[(i%1200)*.01+.002,.5,0]},properties:{index:i}}))};
 const result=associateEnvironmental(points,layer,time);
 assert.equal(result.deltax.counts.matched,10500);assert.deepEqual(result.deltax.range,[0,1199/1200]);
});
test('semantic cloud over 20,000 points and vision over 50 segments',()=>{
 const mask='1'.repeat(4096),segments=range(60).map(()=>({prompt:'tree',score:.8,box:[0,0,1,1],mask}));
 const cloud=associateGeometry({schema:'deltax-registered-points-v1',image_sha256:hash,width:64,height:64,units:'m',source:'synthetic-test',points:range(20500).map(i=>({x:i,y:0,z:0,u:.5,v:.5}))},hash,64,64,segments.slice(0,1));
 assert.equal(cloud.points.length,20500);
 const vision=validateVision({schema:'deltax-vision-v1',image_sha256:hash,width:5000,height:4000,segments,matches:range(30).map(i=>({label:'tree '+i,similarity:i/30}))},hash,5000,4000);
 assert.equal(vision.segments.length,60);assert.equal(vision.matches.length,30);
});
test('territorial AR is not subsampled inside its physical radius',()=>{
 const origin=[-79.5,8.9,20],f=localFrame(origin),src=[[0,0,0],[5,0,0],[0,5,0],[2,2,1]];
 const reg={origin_wgs84:origin,asset_sha256:hash,source:'synthetic-test',controls:src.map((p,i)=>({id:'P'+i,use:i===3?'check':'fit',wgs84:f.toGeo(p)}))};
 const features=range(2000).map(i=>({geometry:{type:'Point',coordinates:f.toGeo([(i%50)*.1,Math.floor(i/50)*.1,0])},properties:{environment:{state:'matched',record:{value:.5}}}}));
 const r=prepareTerritorialAR(reg,{deltax:{asset_sha256:hash,source:'synthetic-test',indicator:'NDVI',unit:'1',observed_at:'2026-03-11T00:00:00Z',range:[0,1]},features});
 assert.equal(r.points.length,2000);assert.equal(r.excluded,0);
});
test('event store accepts more than 10,000 events and restores them',()=>{
 const disk=[],store=createEventStore({persist:e=>disk.push(e)});
 for(const i of range(10050))store.append('DEMO-A','PA',{id:'DEMO-A'+i,kind:'assistance',payload:{need:'water'}});
 assert.equal(createEventStore({initialEvents:disk}).append('DEMO-A','PA',{id:'DEMO-LAST',kind:'assistance',payload:{need:'water'}}).event.sequence,10051);
});
test('twin files, georeferencing controls, stations and clients have no ceiling',()=>{
 const twin=validateTwin({schema:'deltax-twin-v1',id:'DX-1',name:'Large',country:'PA',territory_id:null,source:'synthetic-test',frame:'local-unregistered',assets:[{role:'gaussian',name:'big.ply',bytes:900000000,sha256:hash}]});
 assert.equal(twin.assets[0].bytes,900000000);
 const local=range(80).map(i=>[i,i%7,i%5]),fit=fitSimilarity(local,local.map(p=>p.map(v=>2*v+1)));assert.ok(Math.abs(fit.scale-2)<1e-9);
 assert.equal(validateMission({title:'M',authorized:true,stations:range(45).map(i=>({lat:9,lon:-79,radius:20,hint:'h',code:'CODE-'+i}))}).stations.length,45);
 assert.equal(normalizeClients(range(130).map(i=>({id:'DEMO-C'+i,token:String(i).padStart(32,'0'),country:'PA'}))).length,130);
});
