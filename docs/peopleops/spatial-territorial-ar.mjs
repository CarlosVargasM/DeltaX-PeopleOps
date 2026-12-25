import {localFrame,fitSimilarity,transformPoint} from './spatial-georef.mjs';
const fail=m=>{throw Error(m)}, distance=(a,b)=>Math.hypot(...a.map((x,i)=>x-b[i])), vec=p=>Array.isArray(p)&&p.length===3&&p.every(Number.isFinite);
export function prepareTerritorialAR(reg,overlay){
 if(!reg||!overlay||reg.asset_sha256!==overlay.deltax?.asset_sha256||reg.source!==overlay.deltax.source||!['synthetic-test','field-declared'].includes(reg.source)||!Array.isArray(reg.controls)||!Array.isArray(overlay.features))fail('Invalid source');
 const frame=localFrame(reg.origin_wgs84);
 const fit=reg.controls.filter(p=>p.use==='fit').slice(0,6),check=reg.controls.filter(p=>p.use==='check').slice(0,2);
 if(fit.length<3)fail('Three fit controls required');
 const controls=[...fit,...check].map(p=>({id:p.id,use:p.use,enu:frame.toEnu(p.wgs84)}));
 const first=controls[0].enu;if(controls.some(p=>distance(p.enu,first)>30))fail('Control extent exceeds 30 m');
 // Validate non-collinearity before entering AR.
 fitSimilarity(controls.filter(p=>p.use==='fit').map(p=>p.enu),controls.filter(p=>p.use==='fit').map(p=>p.enu));
 const points=[];let excluded=0;
 for(const f of overlay.features){const c=f.geometry?.coordinates,e=f.properties?.environment;if(f.geometry?.type!=='Point'||!vec(c)||!e||!['matched','outside','ambiguous','quality'].includes(e.state))fail('Invalid overlay point');
 const enu=frame.toEnu(c);if(distance(enu,first)>30){excluded++;continue}
 const value=e.state==='matched'?e.record?.value:null;if(e.state==='matched'&&!Number.isFinite(value))fail('Invalid value');
 points.push({enu,state:e.state,value})}
 if(!points.length)fail('No points within 30 m');
 return {controls,points,excluded,total:overlay.features.length,source:reg.source,indicator:overlay.deltax.indicator,unit:overlay.deltax.unit,observed_at:overlay.deltax.observed_at,range:overlay.deltax.range};
}
export function alignTerritorialAR(prepared,hits){
 if(!prepared||!Array.isArray(hits)||hits.length!==prepared.controls.length||hits.some(p=>!vec(p)))fail('Missing controls');
 const fit=[],dest=[],checks=[];prepared.controls.forEach((p,i)=>{if(p.use==='fit'){fit.push(p.enu);dest.push(hits[i])}else checks.push([p.enu,hits[i]])});
 const t=fitSimilarity(fit,dest);
 const errors=fit.map((p,i)=>distance(transformPoint(t,p),dest[i])),ce=checks.map(([p,q])=>distance(transformPoint(t,p),q));
 const rmse=a=>Math.sqrt(a.reduce((s,x)=>s+x*x,0)/a.length);
 if(Math.abs(t.scale-1)>.03||Math.max(...errors)>.25||ce.some(x=>x>.5))fail('Alignment residual or scale exceeds limits');
 return {transform:t,fit_rmse_m:rmse(errors),check_rmse_m:ce.length?rmse(ce):null,certified:false,points:prepared.points.map(p=>({...p,xr:transformPoint(t,p.enu)}))};
}
export function territorialColor(p,range){
 if(p.state==='outside')return [.52,.57,.60,1];if(p.state==='ambiguous')return [.87,.53,1,1];if(p.state==='quality')return [1,.71,.30,1];
 const f=range&&range[1]>range[0]?Math.max(0,Math.min(1,(p.value-range[0])/(range[1]-range[0]))):.5;
 return f<.5?[.15,.35+f,1-1.4*f,1]:[.15+1.7*(f-.5),.85-.1*(f-.5),.3-.4*(f-.5),1];
}
