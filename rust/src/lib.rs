use jni::objects::{JClass, JLongArray};
use jni::sys::jdouble;
use jni::JNIEnv;

#[no_mangle]
pub extern "system" fn Java_dev_fpsmon_Native_calcFps(
    env: JNIEnv,
    _: JClass,
    ts: JLongArray,
) -> jdouble {
    let len = env.get_array_length(&ts).unwrap_or(0) as usize;
    if len < 2 {
        return 0.0;
    }
    let mut buf = vec![0i64; len];
    if env.get_long_array_region(&ts, 0, &mut buf).is_err() {
        return 0.0;
    }
    let span = (buf[len - 1] - buf[0]) as f64;
    if span <= 0.0 { 0.0 } else { (len - 1) as f64 * 1e9 / span }
}
