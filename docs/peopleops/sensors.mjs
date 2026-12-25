export function parseCO2(csv){
 if(typeof csv!=="string")throw Error("invalid file");
 const lines=csv.replace(/^\uFEFF/,"").trim().split(/\r?\n/);
 if(lines.shift()!=="timestamp,co2_ppm,co2_mass_kg,source,cooperative_id"||lines.length<1)throw Error("invalid DeltaX CO2 format");
 const rows=lines.map(line=>{
 const a=line.split(",");if(a.length!==5)throw Error("invalid row");
 const [time,ppm,,source]=a;
 const t=Date.parse(time);
 if(!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/.test(time)||!Number.isFinite(t)||new Date(t).toISOString()!==time||!/^\d+(?:\.\d+)?$/.test(ppm)||Number(ppm)>1000000||!["MANUAL","UART 0x86"].includes(source))throw Error("invalid reading");
 return {time:t,ppm:Number(ppm),source};
 });
 return rows.sort((a,b)=>a.time-b.time);
}

export function summarizeCO2(rows){
 if(!Array.isArray(rows)||!rows.length)throw Error("no readings");
 let min=Infinity,max=-Infinity,sum=0;
 for(const r of rows){if(!Number.isFinite(r.ppm)||r.ppm<0||r.ppm>1000000)throw Error("invalid ppm");min=Math.min(min,r.ppm);max=Math.max(max,r.ppm);sum+=r.ppm}
 return {count:rows.length,min,max,mean:sum/rows.length,last:rows.at(-1).ppm};
}
