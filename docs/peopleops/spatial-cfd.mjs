const fail=()=>{throw Error('Invalid CFD preview')};
const hash=s=>typeof s==='string'&&/^[a-f0-9]{64}$/.test(s),label=s=>typeof s==='string'&&s.length>0&&s.length<=180;
export function validateCFD(d){
 if(!d||d.schema!=='deltax-cfd-preview-v1'||d.frame!=='local-cartesian-unregistered'||!['controlled','territorial_input'].includes(d.scenario_kind)||d.numerical_acceptance!==true||d.physical_validation!==false||![d.run_id,d.scenario_id,d.source_revision].every(label)||!hash(d.manifest_sha256)||!Array.isArray(d.grid)||d.grid.length!==5||!d.grid.slice(0,3).every(x=>Number.isInteger(x)&&x>0)||!d.grid.slice(3).every(x=>Number.isFinite(x)&&x>0)||!Array.isArray(d.frames)||d.frames.length<2)fail();
 let last=-1;for(const f of d.frames){if(!f||!Number.isFinite(f.time_s)||f.time_s<=last||!hash(f.frame_sha256)||!Array.isArray(f.air)||!Array.isArray(f.water)||!Number.isInteger(f.air_total)||f.air_total<f.air.length||f.air_total>d.grid[0]*d.grid[1]*d.grid[2]||!Number.isInteger(f.water_total)||f.water_total<f.water.length||f.water_total>d.grid[0]*d.grid[1])fail();last=f.time_s;for(const [rows,n] of [[f.air,7],[f.water,6]])for(const row of rows){if(!Array.isArray(row)||row.length!==n||!row.every(v=>Number.isFinite(v))||row.at(-1)<0)fail()}}
 return d;
}
export function vectors(frame,mode){if(!['wind','water','temperature'].includes(mode))fail();return (mode==='water'?frame.water:frame.air).map(r=>({p:{x:r[0],y:r[2],z:-r[1]},v:mode==='water'?[r[3],0,-r[4]]:mode==='wind'?[r[3],r[5],-r[4]]:[0,0,0],value:mode==='temperature'?r[6]:Math.hypot(...(mode==='water'?r.slice(3,5):r.slice(3,6)))}))}
