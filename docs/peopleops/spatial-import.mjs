export function parseGeometry(text,format,scale=1){
 if(typeof text!=="string"||!["ply","obj"].includes(format)||![1,.01,.001].includes(scale))throw Error("invalid file");
 const lines=text.replace(/^\uFEFF/,"").split(/\r?\n/),points=[],faces=[];
 const numeric=s=>{if(!/^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:e[+-]?\d+)?$/i.test(s??""))throw Error("invalid coordinate");const n=Number(s);if(!Number.isFinite(n))throw Error("invalid coordinate");return n};
 const vertex=(x,y,z)=>{const p={x:numeric(x)*scale,y:numeric(y)*scale,z:numeric(z)*scale,source:"external"};if([p.x,p.y,p.z].some(n=>!Number.isFinite(n)))throw Error("coordinate limit");points.push(p)};
 const face=idx=>{if(idx.length!==3||new Set(idx).size!==3||idx.some(i=>!Number.isSafeInteger(i)||i<0||i>=points.length))throw Error("invalid triangle");const v=idx.map(i=>points[i]);const [a,b,c]=v,u=[b.x-a.x,b.y-a.y,b.z-a.z],w=[c.x-a.x,c.y-a.y,c.z-a.z];if(Math.hypot(u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0])<=1e-12)throw Error("degenerate triangle");faces.push({source:"external",vertices:v})};
 if(format==="obj"){
  for(const raw of lines){const s=raw.split("#",1)[0].trim();if(!s)continue;const t=s.split(/\s+/);switch(t[0]){case "v":if(t.length!==4)throw Error("unsupported vertex");vertex(...t.slice(1));break;case "f":if(t.length!==4)throw Error("triangles only");face(t.slice(1).map(v=>{if(!/^-?[1-9]\d*(?:\/(?:-?[1-9]\d*)?(?:\/-?[1-9]\d*)?)?$/.test(v))throw Error("invalid index");const n=Number(v.split("/")[0]);return n>0?n-1:points.length+n}));break;case "vn":case "vt":case "o":case "g":case "s":case "mtllib":case "usemtl":break;default:throw Error("unsupported OBJ record")}}
 }else{
  if(lines[0]?.trim()!=="ply"||lines[1]?.trim()!=="format ascii 1.0")throw Error("ASCII PLY required");
  let i=2,element="",nv=null,nf=0,faceDeclared=false,props=[],faceProp=false,ended=false;
  for(;i<lines.length;i++){const t=lines[i].trim().split(/\s+/);if(t[0]==="end_header"&&t.length===1){ended=true;i++;break}if(["comment","obj_info"].includes(t[0]))continue;if(t[0]==="element"&&t.length===3&&/^\d+$/.test(t[2])){const n=Number(t[2]);if(t[1]==="vertex"&&nv===null&&n>0&&Number.isSafeInteger(n)){nv=n;element="vertex"}else if(t[1]==="face"&&nv!==null&&!faceDeclared&&Number.isSafeInteger(n)){nf=n;faceDeclared=true;element="face"}else throw Error("unsupported element")}else if(t[0]==="property"&&element==="vertex"&&t.length===3&&/^(char|uchar|short|ushort|int|uint|float|double|int8|uint8|int16|uint16|int32|uint32|float32|float64)$/.test(t[1])&&!props.includes(t[2])){props.push(t[2])}else if(t[0]==="property"&&element==="face"&&t.length===5&&t[1]==="list"&&/^(uchar|uint8|char|int8|short|ushort|int|uint|int16|uint16|int32|uint32)$/.test(t[2])&&/^(int|uint|int32|uint32|short|ushort|int16|uint16)$/.test(t[3])&&["vertex_indices","vertex_index"].includes(t[4])&&!faceProp){faceProp=true}else throw Error("unsupported header")}
  if(!ended||nv===null||!["x","y","z"].every(k=>props.includes(k))||(nf&&!faceProp))throw Error("invalid header");
  const indexes=["x","y","z"].map(k=>props.indexOf(k));
  for(let j=0;j<nv;j++){const t=lines[i++]?.trim().split(/\s+/);if(!t||t.length!==props.length)throw Error("invalid vertex row");vertex(...indexes.map(k=>t[k]))}
  for(let j=0;j<nf;j++){const t=lines[i++]?.trim().split(/\s+/);if(!t||t.length!==4||t[0]!=="3"||!t.slice(1).every(v=>/^\d+$/.test(v)))throw Error("triangles only");face(t.slice(1).map(Number))}
  if(lines.slice(i).some(l=>l.trim()))throw Error("trailing data");
 }
 if(!points.length)throw Error("empty geometry");return {points,faces};
}

export function geometryBounds(points){if(!Array.isArray(points)||!points.length)throw Error("no points");const lo={x:Infinity,y:Infinity,z:Infinity},hi={x:-Infinity,y:-Infinity,z:-Infinity};for(const p of points)for(const k of ["x","y","z"]){if(!Number.isFinite(p[k]))throw Error("invalid point");lo[k]=Math.min(lo[k],p[k]);hi[k]=Math.max(hi[k],p[k])}return {x:hi.x-lo.x,y:hi.y-lo.y,z:hi.z-lo.z}}
