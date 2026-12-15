"use strict";
const assert=require("node:assert/strict"),vm=require("node:vm"),fs=require("node:fs");
const source=fs.readFileSync("app/src/main/assets/privacy_fingerprint.js","utf8");
(async()=>{
  for(const protocol of ["https:","http:"]){
    const ctx=vm.createContext({protocol});
    vm.runInContext(`
      const location={protocol};
      class GL {
        getExtension(name){return {name};}
        getSupportedExtensions(){return ["WEBGL_debug_renderer_info","EXT_texture_filter_anisotropic"];}
        drawArrays(){return "drawn";}
      }
      class GL2 {
        getExtension(name){return {name};}
        getSupportedExtensions(){return ["WEBGL_debug_renderer_info","EXT_color_buffer_float"];}
      }
      class Devices { enumerateDevices(){return Promise.resolve([{kind:"audioinput"}]);} }
      const window={WebGLRenderingContext:GL,WebGL2RenderingContext:GL2};
      const navigator={mediaDevices:new Devices()};
    `,ctx);
    vm.runInContext(source,ctx);
    const protectedPage=protocol==="https:";
    assert.equal(vm.runInContext('new GL().getExtension("WEBGL_debug_renderer_info")===null',ctx),protectedPage);
    assert.equal(vm.runInContext('new GL2().getExtension("webgl_DEBUG_renderer_info")===null',ctx),protectedPage);
    assert.equal(vm.runInContext('new GL().getSupportedExtensions().includes("WEBGL_debug_renderer_info")',ctx),!protectedPage);
    assert.equal(vm.runInContext('new GL2().getSupportedExtensions().includes("WEBGL_debug_renderer_info")',ctx),!protectedPage);
    assert.equal(vm.runInContext('new GL().getExtension("EXT_texture_filter_anisotropic").name',ctx),"EXT_texture_filter_anisotropic");
    assert.equal(vm.runInContext('new GL().drawArrays()',ctx),"drawn");
    assert.equal((await vm.runInContext('navigator.mediaDevices.enumerateDevices()',ctx)).length,protectedPage?0:1);
  }
  vm.runInNewContext(source,{location:{protocol:"https:"},window:{},navigator:{}});
  console.log("Fingerprint privacy mock checks passed");
})().catch(err=>{console.error(err);process.exitCode=1;});
