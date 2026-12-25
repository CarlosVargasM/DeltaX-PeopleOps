export function point(p){if(!p||![p.x,p.y,p.z].every(Number.isFinite))throw Error("invalid point");return {x:p.x,y:p.y,z:p.z}}

export function distance(a,b){a=point(a);b=point(b);return Math.hypot(a.x-b.x,a.y-b.y,a.z-b.z)}

export function translation(p){p=point(p);return new Float32Array([1,0,0,0,0,1,0,0,0,0,1,0,p.x,p.y,p.z,1])}

export function multiply(a,b){if(a?.length!==16||b?.length!==16||!Array.from(a).every(Number.isFinite)||!Array.from(b).every(Number.isFinite))throw Error("invalid matrix");const r=new Float32Array(16);for(let col=0;col<4;col++)for(let row=0;row<4;row++)for(let k=0;k<4;k++)r[col*4+row]+=a[k*4+row]*b[col*4+k];return r}

export function createSurvey(){let objects=[],points=[];return {place(p){objects.push(point(p))},measure(p){if(points.length===2)points=[];points.push(point(p));return points.length===2?distance(...points):null},clear(){objects=[];points=[]},snapshot(){return {objects:objects.map(point),points:points.map(point),length:points.length===2?distance(...points):null}}}}
