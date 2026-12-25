export function transformPoint(m,p){if(m?.length!==16||!Array.from(m).every(Number.isFinite)||!p||![p.x,p.y,p.z].every(Number.isFinite))throw Error("invalid transform");const {x,y,z}=p;return {x:m[0]*x+m[4]*y+m[8]*z+m[12],y:m[1]*x+m[5]*y+m[9]*z+m[13],z:m[2]*x+m[6]*y+m[10]*z+m[14]}}

export function depthPoint(u,v,d,projection,world){
 if(![u,v,d].every(Number.isFinite)||u<0||u>1||v<0||v>1||d<=0||projection?.length!==16||!Array.from(projection).every(Number.isFinite)||Math.abs(projection[0])<1e-8||Math.abs(projection[5])<1e-8)throw Error("invalid depth sample");
 // Standard asymmetric perspective: depth is camera-plane distance, not ray length.
 if(Math.abs(projection[11]+1)>1e-5||Math.abs(projection[15])>1e-5||Math.abs(projection[1])+Math.abs(projection[4])+Math.abs(projection[12])+Math.abs(projection[13])>1e-5)throw Error("unsupported projection");
 return transformPoint(world,{x:(2*u-1+projection[8])*d/projection[0],y:(1-2*v+projection[9])*d/projection[5],z:-d});
}

export function sampleDepth(info,projection,world,grid=16){
 if(!info||typeof info.getDepthInMeters!=="function"||!Number.isInteger(grid)||grid<2)throw Error("invalid depth grid");
 const result=[];for(let y=0;y<grid;y++)for(let x=0;x<grid;x++){const u=(x+.5)/grid,v=(y+.5)/grid,d=info.getDepthInMeters(u,v);if(!Number.isFinite(d)||d<=0)continue;result.push(depthPoint(u,v,d,projection,world))}return result;
}

export function createCloud(limit=Infinity){
 if(limit!==Infinity&&(!Number.isSafeInteger(limit)||limit<1))throw Error("invalid limit");
 const cells=new Map(),sources=["depth","plane","hit"];
 return {add(list,source){if(!sources.includes(source)||!Array.isArray(list))throw Error("invalid capture");let added=0;for(const p of list){if(cells.size>=limit)throw Error("Explicit cloud capacity exceeded");if(!p||![p.x,p.y,p.z].every(x=>Number.isFinite(x)))continue;const key=[p.x,p.y,p.z].map(x=>Math.round(x*50)).join(":");if(!cells.has(key)){cells.set(key,{x:p.x,y:p.y,z:p.z,source});added++}}return added},clear(){cells.clear()},snapshot(){return Array.from(cells.values(),p=>({...p}))},get size(){return cells.size}};
}

export function toPLY(points){
 if(!Array.isArray(points)||!points.every(p=>p&&[p.x,p.y,p.z].every(x=>Number.isFinite(x))&&["depth","plane","hit"].includes(p.source)))throw Error("invalid cloud");
 const ids={depth:1,plane:2,hit:3};
 return ["ply","format ascii 1.0","comment DeltaX local XR coordinates metres; not georeferenced","comment source 1 depth 2 plane boundary 3 hit test","element vertex "+points.length,"property float x","property float y","property float z","property uchar source","end_header",...points.map(p=>[p.x.toFixed(5),p.y.toFixed(5),p.z.toFixed(5),ids[p.source]].join(" ")),""].join("\n");
}
