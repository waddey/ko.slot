//! Hardware-accelerated OpenGL ES 3.0 / 2.0 framebuffer management for libretro
//! `RETRO_ENVIRONMENT_SET_HW_RENDER` cores (e.g. PPSSPP), with runtime GPU
//! capability detection and automatic depth/stencil FBO fallbacks for broad
//! Android SoC & driver compatibility (Adreno, Mali, Immortalis, PowerVR, Xclipse, Tegra).

use std::ffi::{c_char, c_void};
use std::sync::atomic::{AtomicBool, Ordering};

use crate::ffi::HwRenderCallback;

static IS_GLES3: AtomicBool = AtomicBool::new(false);
static CURRENT_FBO: std::sync::atomic::AtomicU32 = std::sync::atomic::AtomicU32::new(0);

pub struct HwRender {
    pub enabled: bool,
    pub cb: Option<HwRenderCallback>,
    pub fbo: u32,
    pub tex: u32,
    pub depth_stencil: u32,
    pub alloc_size: (u32, u32),
    pub pending_size: Option<(u32, u32)>,
    pub frame_valid: bool,
    pub bottom_left_origin: bool,
    pub want_depth: bool,
    pub want_stencil: bool,
    pub is_gles3: bool,
    pub fbo_failed: bool,
}

impl Default for HwRender {
    fn default() -> Self {
        Self {
            enabled: false,
            cb: None,
            fbo: 0,
            tex: 0,
            depth_stencil: 0,
            alloc_size: (0, 0),
            pending_size: None,
            frame_valid: false,
            bottom_left_origin: true,
            want_depth: false,
            want_stencil: false,
            is_gles3: false,
            fbo_failed: false,
        }
    }
}

#[cfg(target_os = "android")]
mod gl_sys {
    use std::ffi::{c_char, c_int, c_uint, c_void};

    pub const GL_VERSION: c_uint = 0x1F02;
    pub const GL_FRAMEBUFFER: c_uint = 0x8D40;
    pub const GL_FRAMEBUFFER_COMPLETE: c_uint = 0x8CD5;
    pub const GL_RENDERBUFFER: c_uint = 0x8D41;
    pub const GL_COLOR_ATTACHMENT0: c_uint = 0x8CE0;
    pub const GL_DEPTH_ATTACHMENT: c_uint = 0x8D00;
    pub const GL_DEPTH_STENCIL_ATTACHMENT: c_uint = 0x821A;
    pub const GL_DEPTH24_STENCIL8: c_uint = 0x88F0;
    pub const GL_DEPTH_COMPONENT16: c_uint = 0x81A5;
    pub const GL_TEXTURE_2D: c_uint = 0x0DE1;
    pub const GL_TEXTURE0: c_uint = 0x84C0;
    pub const GL_TEXTURE_MIN_FILTER: c_uint = 0x2801;
    pub const GL_TEXTURE_MAG_FILTER: c_uint = 0x2800;
    pub const GL_TEXTURE_WRAP_S: c_uint = 0x2802;
    pub const GL_TEXTURE_WRAP_T: c_uint = 0x2803;
    pub const GL_LINEAR: c_int = 0x2601;
    pub const GL_CLAMP_TO_EDGE: c_int = 0x812F;
    pub const GL_RGBA: c_uint = 0x1908;
    pub const GL_RGBA8: c_uint = 0x8058;
    pub const GL_UNSIGNED_BYTE: c_uint = 0x1401;
    pub const GL_ARRAY_BUFFER: c_uint = 0x8892;
    pub const GL_ELEMENT_ARRAY_BUFFER: c_uint = 0x8893;
    pub const GL_UNIFORM_BUFFER: c_uint = 0x8A11;
    pub const GL_PIXEL_PACK_BUFFER: c_uint = 0x88EB;
    pub const GL_PIXEL_UNPACK_BUFFER: c_uint = 0x88EC;
    pub const GL_DEPTH_TEST: c_uint = 0x0B71;
    pub const GL_STENCIL_TEST: c_uint = 0x0B90;
    pub const GL_CULL_FACE: c_uint = 0x0B44;
    pub const GL_SCISSOR_TEST: c_uint = 0x0C11;
    pub const GL_DITHER: c_uint = 0x0BD0;
    pub const GL_BLEND: c_uint = 0x0BE2;
    pub const GL_POLYGON_OFFSET_FILL: c_uint = 0x8037;
    pub const GL_SAMPLE_ALPHA_TO_COVERAGE: c_uint = 0x809E;
    pub const GL_SAMPLE_COVERAGE: c_uint = 0x80A0;
    pub const GL_UNPACK_ALIGNMENT: c_uint = 0x0CF5;
    pub const GL_UNPACK_ROW_LENGTH: c_uint = 0x0CF2;
    pub const GL_UNPACK_SKIP_ROWS: c_uint = 0x0CF3;
    pub const GL_UNPACK_SKIP_PIXELS: c_uint = 0x0CF4;
    pub const GL_PACK_ROW_LENGTH: c_uint = 0x0D02;
    pub const GL_PACK_ALIGNMENT: c_uint = 0x0D05;
    pub const GL_FUNC_ADD: c_uint = 0x8006;
    pub const GL_SRC_ALPHA: c_uint = 0x0302;
    pub const GL_ONE_MINUS_SRC_ALPHA: c_uint = 0x0303;
    pub const GL_CCW: c_uint = 0x0901;
    pub const GL_BACK: c_uint = 0x0405;
    pub const GL_COLOR_BUFFER_BIT: c_uint = 0x4000;
    pub const GL_DEPTH_BUFFER_BIT: c_uint = 0x0100;
    pub const GL_STENCIL_BUFFER_BIT: c_uint = 0x0400;

    #[link(name = "EGL")]
    unsafe extern "C" {
        pub fn eglGetProcAddress(procname: *const c_char) -> *const c_void;
    }

    #[link(name = "GLESv3")]
    unsafe extern "C" {
        pub fn glGetString(name: c_uint) -> *const u8;
        pub fn glCheckFramebufferStatus(target: c_uint) -> c_uint;
        pub fn glGenFramebuffers(n: c_int, framebuffers: *mut c_uint);
        pub fn glDeleteFramebuffers(n: c_int, framebuffers: *const c_uint);
        pub fn glBindFramebuffer(target: c_uint, framebuffer: c_uint);
        pub fn glFramebufferTexture2D(
            target: c_uint,
            attachment: c_uint,
            textarget: c_uint,
            texture: c_uint,
            level: c_int,
        );
        pub fn glGenRenderbuffers(n: c_int, renderbuffers: *mut c_uint);
        pub fn glDeleteRenderbuffers(n: c_int, renderbuffers: *const c_uint);
        pub fn glBindRenderbuffer(target: c_uint, renderbuffer: c_uint);
        pub fn glRenderbufferStorage(
            target: c_uint,
            internalformat: c_uint,
            width: c_int,
            height: c_int,
        );
        pub fn glFramebufferRenderbuffer(
            target: c_uint,
            attachment: c_uint,
            renderbuffertarget: c_uint,
            renderbuffer: c_uint,
        );
        pub fn glGenTextures(n: c_int, textures: *mut c_uint);
        pub fn glDeleteTextures(n: c_int, textures: *const c_uint);
        pub fn glBindTexture(target: c_uint, texture: c_uint);
        pub fn glTexImage2D(
            target: c_uint,
            level: c_int,
            internalformat: c_int,
            width: c_int,
            height: c_int,
            border: c_int,
            format: c_uint,
            type_: c_uint,
            pixels: *const c_void,
        );
        pub fn glTexParameteri(target: c_uint, pname: c_uint, param: c_int);
        pub fn glViewport(x: c_int, y: c_int, width: c_int, height: c_int);
        pub fn glClearColor(r: f32, g: f32, b: f32, a: f32);
        pub fn glClear(mask: c_uint);
        pub fn glUseProgram(program: c_uint);
        pub fn glBindVertexArray(array: c_uint);
        pub fn glBindSampler(unit: c_uint, sampler: c_uint);
        pub fn glVertexAttribDivisor(index: c_uint, divisor: c_uint);
        pub fn glDisableVertexAttribArray(index: c_uint);
        pub fn glBindBuffer(target: c_uint, buffer: c_uint);
        pub fn glDisable(cap: c_uint);
        pub fn glColorMask(r: u8, g: u8, b: u8, a: u8);
        pub fn glDepthMask(flag: u8);
        pub fn glStencilMask(mask: c_uint);
        pub fn glBlendEquation(mode: c_uint);
        pub fn glBlendFunc(sfactor: c_uint, dfactor: c_uint);
        pub fn glFrontFace(mode: c_uint);
        pub fn glCullFace(mode: c_uint);
        pub fn glActiveTexture(texture: c_uint);
        pub fn glPixelStorei(pname: c_uint, param: c_int);
    }
}

impl HwRender {
    pub fn current_fbo() -> u32 {
        CURRENT_FBO.load(Ordering::Acquire)
    }

    /// Detect at runtime whether the active EGL context is OpenGL ES 3.x.
    pub fn detect_gles3() -> bool {
        #[cfg(target_os = "android")]
        unsafe {
            let ptr = gl_sys::glGetString(gl_sys::GL_VERSION);
            if ptr.is_null() {
                return IS_GLES3.load(Ordering::Acquire);
            }
            let ver = std::ffi::CStr::from_ptr(ptr as *const c_char).to_string_lossy();
            let gles3 = ver.contains("OpenGL ES 3.");
            IS_GLES3.store(gles3, Ordering::Release);
            gles3
        }
        #[cfg(not(target_os = "android"))]
        {
            false
        }
    }

    pub fn ensure_fbo(&mut self, width: u32, height: u32) -> bool {
        let w = width.clamp(64, 1920);
        let h = height.clamp(64, 1080);
        if self.fbo != 0 && self.alloc_size == (w, h) && !self.fbo_failed {
            return true;
        }
        self.is_gles3 = Self::detect_gles3();
        self.fbo_failed = false;

        #[cfg(target_os = "android")]
        unsafe {
            self.release_gl();
            let mut fbo = 0u32;
            let mut tex = 0u32;
            let internal_fmt = if self.is_gles3 { gl_sys::GL_RGBA8 } else { gl_sys::GL_RGBA };
            gl_sys::glGenTextures(1, &mut tex);
            gl_sys::glBindTexture(gl_sys::GL_TEXTURE_2D, tex);
            gl_sys::glTexImage2D(
                gl_sys::GL_TEXTURE_2D,
                0,
                internal_fmt as i32,
                w as i32,
                h as i32,
                0,
                gl_sys::GL_RGBA,
                gl_sys::GL_UNSIGNED_BYTE,
                std::ptr::null(),
            );
            gl_sys::glTexParameteri(gl_sys::GL_TEXTURE_2D, gl_sys::GL_TEXTURE_MIN_FILTER, gl_sys::GL_LINEAR);
            gl_sys::glTexParameteri(gl_sys::GL_TEXTURE_2D, gl_sys::GL_TEXTURE_MAG_FILTER, gl_sys::GL_LINEAR);
            gl_sys::glTexParameteri(gl_sys::GL_TEXTURE_2D, gl_sys::GL_TEXTURE_WRAP_S, gl_sys::GL_CLAMP_TO_EDGE);
            gl_sys::glTexParameteri(gl_sys::GL_TEXTURE_2D, gl_sys::GL_TEXTURE_WRAP_T, gl_sys::GL_CLAMP_TO_EDGE);

            gl_sys::glGenFramebuffers(1, &mut fbo);
            gl_sys::glBindFramebuffer(gl_sys::GL_FRAMEBUFFER, fbo);
            gl_sys::glFramebufferTexture2D(
                gl_sys::GL_FRAMEBUFFER,
                gl_sys::GL_COLOR_ATTACHMENT0,
                gl_sys::GL_TEXTURE_2D,
                tex,
                0,
            );

            let mut rbo = 0u32;
            let mut has_depth = false;
            let mut has_stencil = false;
            if self.want_depth || self.want_stencil {
                gl_sys::glGenRenderbuffers(1, &mut rbo);
                gl_sys::glBindRenderbuffer(gl_sys::GL_RENDERBUFFER, rbo);
                if self.is_gles3 && self.want_stencil {
                    gl_sys::glRenderbufferStorage(
                        gl_sys::GL_RENDERBUFFER,
                        gl_sys::GL_DEPTH24_STENCIL8,
                        w as i32,
                        h as i32,
                    );
                    gl_sys::glFramebufferRenderbuffer(
                        gl_sys::GL_FRAMEBUFFER,
                        gl_sys::GL_DEPTH_STENCIL_ATTACHMENT,
                        gl_sys::GL_RENDERBUFFER,
                        rbo,
                    );
                    has_depth = true;
                    has_stencil = true;
                } else {
                    gl_sys::glRenderbufferStorage(
                        gl_sys::GL_RENDERBUFFER,
                        gl_sys::GL_DEPTH_COMPONENT16,
                        w as i32,
                        h as i32,
                    );
                    gl_sys::glFramebufferRenderbuffer(
                        gl_sys::GL_FRAMEBUFFER,
                        gl_sys::GL_DEPTH_ATTACHMENT,
                        gl_sys::GL_RENDERBUFFER,
                        rbo,
                    );
                    has_depth = true;
                }

                // Driver fallback: if DEPTH24_STENCIL8 fails completeness (older PowerVR / Mali),
                // retry automatically with DEPTH_COMPONENT16 depth-only attachment.
                if has_stencil
                    && gl_sys::glCheckFramebufferStatus(gl_sys::GL_FRAMEBUFFER)
                        != gl_sys::GL_FRAMEBUFFER_COMPLETE
                {
                    gl_sys::glFramebufferRenderbuffer(
                        gl_sys::GL_FRAMEBUFFER,
                        gl_sys::GL_DEPTH_STENCIL_ATTACHMENT,
                        gl_sys::GL_RENDERBUFFER,
                        0,
                    );
                    gl_sys::glRenderbufferStorage(
                        gl_sys::GL_RENDERBUFFER,
                        gl_sys::GL_DEPTH_COMPONENT16,
                        w as i32,
                        h as i32,
                    );
                    gl_sys::glFramebufferRenderbuffer(
                        gl_sys::GL_FRAMEBUFFER,
                        gl_sys::GL_DEPTH_ATTACHMENT,
                        gl_sys::GL_RENDERBUFFER,
                        rbo,
                    );
                    has_stencil = false;
                }
            }

            let status = gl_sys::glCheckFramebufferStatus(gl_sys::GL_FRAMEBUFFER);
            if status != gl_sys::GL_FRAMEBUFFER_COMPLETE {
                self.fbo = fbo;
                self.tex = tex;
                self.depth_stencil = rbo;
                self.release_gl();
                gl_sys::glBindFramebuffer(gl_sys::GL_FRAMEBUFFER, 0);
                gl_sys::glBindTexture(gl_sys::GL_TEXTURE_2D, 0);
                self.fbo_failed = true;
                return false;
            }

            gl_sys::glViewport(0, 0, w as i32, h as i32);
            gl_sys::glClearColor(0.0, 0.0, 0.0, 1.0);
            gl_sys::glClear(
                gl_sys::GL_COLOR_BUFFER_BIT
                    | if has_depth { gl_sys::GL_DEPTH_BUFFER_BIT } else { 0 }
                    | if has_stencil { gl_sys::GL_STENCIL_BUFFER_BIT } else { 0 },
            );
            gl_sys::glBindFramebuffer(gl_sys::GL_FRAMEBUFFER, 0);
            gl_sys::glBindTexture(gl_sys::GL_TEXTURE_2D, 0);

            self.fbo = fbo;
            self.tex = tex;
            self.depth_stencil = rbo;
            CURRENT_FBO.store(fbo, Ordering::Release);
        }
        self.alloc_size = (w, h);
        true
    }

    pub fn bind_fbo(&self) {
        if !self.enabled || self.fbo == 0 {
            return;
        }
        #[cfg(target_os = "android")]
        unsafe {
            gl_sys::glBindFramebuffer(gl_sys::GL_FRAMEBUFFER, self.fbo);
            gl_sys::glViewport(0, 0, self.alloc_size.0 as i32, self.alloc_size.1 as i32);
        }
    }

    pub fn restore_gl_state() {
        #[cfg(target_os = "android")]
        unsafe {
            gl_sys::glBindFramebuffer(gl_sys::GL_FRAMEBUFFER, 0);
            gl_sys::glBindRenderbuffer(gl_sys::GL_RENDERBUFFER, 0);
            // Only touch GLES 3.x entrypoints when running on an ES 3.x context.
            if IS_GLES3.load(Ordering::Acquire) {
                gl_sys::glBindVertexArray(0);
                for u in 0..8 {
                    gl_sys::glBindSampler(u, 0);
                }
                gl_sys::glBindBuffer(gl_sys::GL_UNIFORM_BUFFER, 0);
                gl_sys::glBindBuffer(gl_sys::GL_PIXEL_UNPACK_BUFFER, 0);
                gl_sys::glBindBuffer(gl_sys::GL_PIXEL_PACK_BUFFER, 0);
                for a in 0..8 {
                    gl_sys::glVertexAttribDivisor(a, 0);
                }
                gl_sys::glPixelStorei(gl_sys::GL_UNPACK_ROW_LENGTH, 0);
                gl_sys::glPixelStorei(gl_sys::GL_UNPACK_SKIP_ROWS, 0);
                gl_sys::glPixelStorei(gl_sys::GL_UNPACK_SKIP_PIXELS, 0);
                gl_sys::glPixelStorei(gl_sys::GL_PACK_ROW_LENGTH, 0);
            }
            for a in 1..8 {
                gl_sys::glDisableVertexAttribArray(a);
            }
            gl_sys::glBindBuffer(gl_sys::GL_ARRAY_BUFFER, 0);
            gl_sys::glBindBuffer(gl_sys::GL_ELEMENT_ARRAY_BUFFER, 0);
            gl_sys::glUseProgram(0);
            gl_sys::glDisable(gl_sys::GL_DEPTH_TEST);
            gl_sys::glDisable(gl_sys::GL_STENCIL_TEST);
            gl_sys::glDisable(gl_sys::GL_CULL_FACE);
            gl_sys::glDisable(gl_sys::GL_SCISSOR_TEST);
            gl_sys::glDisable(gl_sys::GL_DITHER);
            gl_sys::glDisable(gl_sys::GL_BLEND);
            gl_sys::glDisable(gl_sys::GL_POLYGON_OFFSET_FILL);
            gl_sys::glDisable(gl_sys::GL_SAMPLE_ALPHA_TO_COVERAGE);
            gl_sys::glDisable(gl_sys::GL_SAMPLE_COVERAGE);
            gl_sys::glColorMask(1, 1, 1, 1);
            gl_sys::glDepthMask(1);
            gl_sys::glStencilMask(0xFF);
            gl_sys::glBlendEquation(gl_sys::GL_FUNC_ADD);
            gl_sys::glBlendFunc(gl_sys::GL_SRC_ALPHA, gl_sys::GL_ONE_MINUS_SRC_ALPHA);
            gl_sys::glFrontFace(gl_sys::GL_CCW);
            gl_sys::glCullFace(gl_sys::GL_BACK);
            for u in (0..4).rev() {
                gl_sys::glActiveTexture(gl_sys::GL_TEXTURE0 + u);
                gl_sys::glBindTexture(gl_sys::GL_TEXTURE_2D, 0);
            }
            gl_sys::glPixelStorei(gl_sys::GL_UNPACK_ALIGNMENT, 4);
            gl_sys::glPixelStorei(gl_sys::GL_PACK_ALIGNMENT, 4);
        }
    }

    #[cfg(target_os = "android")]
    unsafe fn release_gl(&mut self) {
        if self.depth_stencil != 0 {
            gl_sys::glDeleteRenderbuffers(1, &self.depth_stencil);
            self.depth_stencil = 0;
        }
        if self.tex != 0 {
            gl_sys::glDeleteTextures(1, &self.tex);
            self.tex = 0;
        }
        if self.fbo != 0 {
            gl_sys::glDeleteFramebuffers(1, &self.fbo);
            self.fbo = 0;
        }
        CURRENT_FBO.store(0, Ordering::Release);
        self.alloc_size = (0, 0);
    }

    pub fn destroy(&mut self) {
        if let Some(cb) = self.cb {
            if let Some(destroy) = cb.context_destroy {
                unsafe { destroy() };
            }
        }
        #[cfg(target_os = "android")]
        unsafe {
            self.release_gl();
        }
        CURRENT_FBO.store(0, Ordering::Release);
        Self::restore_gl_state();
        self.enabled = false;
        self.cb = None;
        self.frame_valid = false;
        self.fbo_failed = false;
        self.pending_size = None;
    }
}

pub unsafe fn get_proc_address(sym: *const c_char) -> *const c_void {
    if sym.is_null() {
        return std::ptr::null();
    }
    #[cfg(target_os = "android")]
    {
        gl_sys::eglGetProcAddress(sym)
    }
    #[cfg(not(target_os = "android"))]
    {
        std::ptr::null()
    }
}
