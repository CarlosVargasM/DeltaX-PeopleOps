export function valid(p){return p&&[p.x,p.y,p.z].every(x=>Number.isFinite(x))}

export function edge(a,b){return Math.hypot(a.x-b.x,a.y-b.y,a.z-b.z)}

export function triangle(a,b,c){const u=[b.x-a.x,b.y-a.y,b.z-a.z],v=[c.x-a.x,c.y-a.y,c.z-a.z];return Math.hypot(u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0])>1e-8}

export function gridMesh(grid,width,height,maxEdge=.35){
 if(!Array.isArray(grid)||!Number.isInteger(width)||!Number.isInteger(height)||width<2||height<2||grid.length!==width*height||!Number.isFinite(maxEdge)||maxEdge<=0)throw Error("invalid grid");
 const faces=[];const add=(a,b,c)=>{if([a,b,c].every(valid)&&Math.max(edge(a,b),edge(b,c),edge(c,a))<=maxEdge&&triangle(a,b,c))faces.push([a,b,c].map(p=>({x:p.x,y:p.y,z:p.z})))};
 for(let y=0;y<height-1;y++)for(let x=0;x<width-1;x++){const i=y*width+x,a=grid[i],b=grid[i+1],c=grid[i+width],d=grid[i+width+1];add(a,c,b);add(b,c,d)}return faces;
}

export function planeMesh(poly){
 if(!Array.isArray(poly)||poly.length<3||!poly.every(valid))return [];
 // Fan is used only for convex, approximately coplanar polygons.
 let normal=null;for(let i=1;i<poly.length-1;i++){const a=poly[0],b=poly[i],c=poly[i+1],u=[b.x-a.x,b.y-a.y,b.z-a.z],v=[c.x-a.x,c.y-a.y,c.z-a.z],n=[u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]],l=Math.hypot(...n);if(l>1e-8){normal=n.map(x=>x/l);break}}
 if(!normal)return [];const o=poly[0];if(poly.some(p=>Math.abs((p.x-o.x)*normal[0]+(p.y-o.y)*normal[1]+(p.z-o.z)*normal[2])>.01))return [];
 let sign=0;for(let i=0;i<poly.length;i++){const a=poly[i],b=poly[(i+1)%poly.length],c=poly[(i+2)%poly.length],u=[b.x-a.x,b.y-a.y,b.z-a.z],v=[c.x-b.x,c.y-b.y,c.z-b.z],d=(u[1]*v[2]-u[2]*v[1])*normal[0]+(u[2]*v[0]-u[0]*v[2])*normal[1]+(u[0]*v[1]-u[1]*v[0])*normal[2];if(Math.abs(d)>1e-8){if(sign&&Math.sign(d)!==sign)return [];sign=Math.sign(d)}}
 const faces=[];for(let i=1;i<poly.length-1;i++)if(triangle(o,poly[i],poly[i+1]))faces.push([o,poly[i],poly[i+1]].map(p=>({x:p.x,y:p.y,z:p.z})));return faces;
}

export function createMesh(limit=Infinity){if(limit!==Infinity&&(!Number.isSafeInteger(limit)||limit<1))throw Error("invalid limit");const faces=[],keys=new Set();return {add(list,source){if(!["depth","plane"].includes(source)||!Array.isArray(list))throw Error("invalid faces");for(const f of list){if(faces.length>=limit)throw Error("Explicit mesh capacity exceeded");if(!Array.isArray(f)||f.length!==3||!f.every(valid)||!triangle(...f))continue;const key=f.map(p=>[p.x,p.y,p.z].map(v=>Math.round(v*50)).join(",")).sort().join(";");if(keys.has(key))continue;keys.add(key);faces.push({source,vertices:f.map(p=>({x:p.x,y:p.y,z:p.z}))})}},clear(){faces.length=0;keys.clear()},snapshot(){return faces.map(f=>({source:f.source,vertices:f.vertices.map(p=>({...p}))}))},get size(){return faces.length}}}

export function meshOBJ(faces){if(!Array.isArray(faces)||!faces.every(f=>["depth","plane"].includes(f.source)&&f.vertices?.length===3&&f.vertices.every(valid)))throw Error("invalid mesh");const out=["# DeltaX experimental local mesh in metres; not georeferenced"];let i=1;for(const f of faces){for(const p of f.vertices)out.push("v "+[p.x,p.y,p.z].map(x=>x.toFixed(5)).join(" "));out.push("f "+i+" "+(i+1)+" "+(i+2));i+=3}return out.join("\n")+"\n"}

export function orbitProject(p,center,yaw,pitch,scale,w,h){const x=p.x-center.x,y=p.y-center.y,z=p.z-center.z,c=Math.cos(yaw),s=Math.sin(yaw),a=Math.cos(pitch),b=Math.sin(pitch),u=x*c-z*s,v=x*s+z*c;return {x:w/2+u*scale,y:h/2-(y*a-v*b)*scale,z:y*b+v*a}}
