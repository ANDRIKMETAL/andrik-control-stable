const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const script=fs.readFileSync(process.argv[2] || require('node:path').join(__dirname,'../assets/home-links-r1453.js'),'utf8');
function setup({embedded=false,throwTop=false}={}){
 const listeners={}, assigned=[];
 const anchor={href:'',textContent:'Все синглы',setAttribute(){},closest:()=>anchor};
 const location={origin:'https://andrikmetal.com',assign(x){assigned.push(x)},set href(x){assigned.push(x)}};
 const document={readyState:'complete',getElementById:()=>null,querySelectorAll:()=>[anchor],addEventListener:(type,fn)=>listeners[type]=fn};
 const window={location,addEventListener:(type,fn)=>listeners[type]=fn};
 window.top=embedded?{location:{assign(x){if(throwTop)throw Error('blocked');assigned.push(x)}}}:window;
 vm.runInNewContext(script,{window,document,URL});
 function click(overrides={}){
  const ev={target:anchor,button:0,preventDefault(){this.prevented=true},stopImmediatePropagation(){this.stopped=true},...overrides};
  listeners.click(ev);return ev;
 }
 return {anchor,assigned,click,listeners,location};
}
for(const options of [{},{embedded:true},{embedded:true,throwTop:true}]){
 let a=setup(options);
 a.click();assert.equal(a.assigned.length,1);assert.equal(a.assigned[0],'https://andrikmetal.com/singles?view=all&v=1453');
 if(a.listeners.pageshow)a.listeners.pageshow({persisted:true});
 a.click();assert.equal(a.assigned.length,2,'Back restored JS closure: second click swallowed');
 a.click();assert.equal(a.assigned.length,3,'third click swallowed');
 const modifier=a.click({ctrlKey:true});assert.equal(modifier.prevented,undefined,'modifier clicks should keep native link');
 const other=a.click({target:{closest:()=>null}});assert.equal(other.prevented,undefined);
 const blocked=a.click({defaultPrevented:true});assert.equal(blocked.prevented,undefined);
 assert.equal(a.assigned.length,3);
 console.log('PASS',JSON.stringify(options));
}
