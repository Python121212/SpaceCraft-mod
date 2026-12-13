use jni::objects::{JClass, JFloatArray};
use jni::sys::{jfloat, jlong};
use jni::JNIEnv;
use rapier3d::prelude::*;
use std::collections::HashMap;
use std::sync::{Mutex, OnceLock};

static WORLD: OnceLock<Mutex<RapierWorld>> = OnceLock::new();

struct RapierWorld {
    pipeline: PhysicsPipeline,
    gravity: Vector<Real>,
    integration_parameters: IntegrationParameters,
    islands: IslandManager,
    broad_phase: BroadPhase,
    narrow_phase: NarrowPhase,
    bodies: RigidBodySet,
    colliders: ColliderSet,
    impulse_joints: ImpulseJointSet,
    multibody_joints: MultibodyJointSet,
    ccd_solver: CCDSolver,
    body_handles: HashMap<i64, RigidBodyHandle>,
    environment_handles: HashMap<i64, Vec<ColliderHandle>>,
    next_body_id: i64,
}

impl RapierWorld {
    fn new() -> Self {
        let mut integration_parameters = IntegrationParameters::default();
        integration_parameters.dt = 1.0 / 20.0;
        Self {
            pipeline: PhysicsPipeline::new(),
            gravity: vector![0.0, -9.81, 0.0],
            integration_parameters,
            islands: IslandManager::new(),
            broad_phase: BroadPhase::new(),
            narrow_phase: NarrowPhase::new(),
            bodies: RigidBodySet::new(),
            colliders: ColliderSet::new(),
            impulse_joints: ImpulseJointSet::new(),
            multibody_joints: MultibodyJointSet::new(),
            ccd_solver: CCDSolver::new(),
            body_handles: HashMap::new(),
            environment_handles: HashMap::new(),
            next_body_id: 1,
        }
    }

    fn step(&mut self) {
        self.pipeline.step(
            &self.gravity,
            &self.integration_parameters,
            &mut self.islands,
            &mut self.broad_phase,
            &mut self.narrow_phase,
            &mut self.bodies,
            &mut self.colliders,
            &mut self.impulse_joints,
            &mut self.multibody_joints,
            &mut self.ccd_solver,
            None,
            &(),
            &(),
        );
    }
}

fn world() -> &'static Mutex<RapierWorld> {
    WORLD.get_or_init(|| Mutex::new(RapierWorld::new()))
}

fn lock_world() -> std::sync::MutexGuard<'static, RapierWorld> {
    world().lock().unwrap_or_else(|poisoned| poisoned.into_inner())
}

#[no_mangle]
pub extern "system" fn Java_com_example_spacecraft_physics_RapierNative_createBody(
    mut env: JNIEnv,
    _class: JClass,
    center_x: jfloat,
    center_y: jfloat,
    center_z: jfloat,
    local_boxes: JFloatArray,
    density: jfloat,
) -> jlong {
    let Ok(length) = env.get_array_length(&local_boxes) else {
        return 0;
    };
    if length < 0 || length % 6 != 0 {
        return 0;
    }
    let mut values = vec![0.0_f32; length as usize];
    if env.get_float_array_region(&local_boxes, 0, &mut values).is_err() {
        return 0;
    }

    let mut world = lock_world();
    let body = RigidBodyBuilder::dynamic()
        .translation(vector![center_x, center_y, center_z])
        .can_sleep(false)
        .build();
    let body_handle = world.bodies.insert(body);
    let boxes: Vec<[f32; 6]> = values
        .chunks_exact(6)
        .map(|item| [item[0], item[1], item[2], item[3], item[4], item[5]])
        .collect();
    let boxes = if boxes.is_empty() {
        vec![[0.0, 0.0, 0.0, 0.5, 0.5, 0.5]]
    } else {
        boxes
    };
    for item in boxes {
        if item[3] <= 0.0 || item[4] <= 0.0 || item[5] <= 0.0 {
            continue;
        }
        let collider = ColliderBuilder::cuboid(item[3], item[4], item[5])
            .translation(vector![item[0], item[1], item[2]])
            .density(density.max(0.01))
            .friction(0.75)
            .restitution(0.05)
            .build();
        {
            let RapierWorld { colliders, bodies, .. } = &mut *world;
            colliders.insert_with_parent(collider, body_handle, bodies);
        }
    }

    let id = world.next_body_id;
    world.next_body_id = world.next_body_id.saturating_add(1);
    world.body_handles.insert(id, body_handle);
    id as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_example_spacecraft_physics_RapierNative_destroyBody(
    _env: JNIEnv,
    _class: JClass,
    body_id: jlong,
) {
    let mut world = lock_world();
    let id = body_id as i64;
    if let Some(handles) = world.environment_handles.remove(&id) {
        for handle in handles {
            let RapierWorld { colliders, islands, bodies, .. } = &mut *world;
            colliders.remove(handle, islands, bodies, true);
        }
    }
    if let Some(handle) = world.body_handles.remove(&id) {
        let RapierWorld {
            bodies,
            islands,
            colliders,
            impulse_joints,
            multibody_joints,
            ..
        } = &mut *world;
        bodies.remove(handle, islands, colliders, impulse_joints, multibody_joints, true);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_example_spacecraft_physics_RapierNative_step(
    _env: JNIEnv,
    _class: JClass,
) {
    lock_world().step();
}

#[no_mangle]
pub extern "system" fn Java_com_example_spacecraft_physics_RapierNative_getPose(
    mut env: JNIEnv,
    _class: JClass,
    body_id: jlong,
) -> jni::sys::jfloatArray {
    let values = {
        let world = lock_world();
        world
            .body_handles
            .get(&(body_id as i64))
            .and_then(|handle| world.bodies.get(*handle))
            .map(|body| {
                let position = body.translation();
                let rotation = body.rotation();
                let velocity = body.linvel();
                [
                    position.x,
                    position.y,
                    position.z,
                    rotation.i,
                    rotation.j,
                    rotation.k,
                    rotation.w,
                    velocity.x,
                    velocity.y,
                    velocity.z,
                ]
            })
    };

    match values {
        Some(values) => match env.new_float_array(values.len() as i32) {
            Ok(array) => {
                if env.set_float_array_region(&array, 0, &values).is_err() {
                    return std::ptr::null_mut();
                }
                array.into_raw()
            }
            Err(_) => std::ptr::null_mut(),
        },
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_example_spacecraft_physics_RapierNative_applyImpulse(
    _env: JNIEnv,
    _class: JClass,
    body_id: jlong,
    x: jfloat,
    y: jfloat,
    z: jfloat,
) {
    let mut world = lock_world();
    let Some(handle) = world.body_handles.get(&(body_id as i64)).copied() else {
        return;
    };
    if let Some(body) = world.bodies.get_mut(handle) {
        body.apply_impulse(vector![x, y, z], true);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_example_spacecraft_physics_RapierNative_setEnvironment(
    mut env: JNIEnv,
    _class: JClass,
    body_id: jlong,
    boxes: JFloatArray,
) {
    let Ok(length) = env.get_array_length(&boxes) else {
        return;
    };
    if length < 0 || length % 6 != 0 {
        return;
    }
    let mut values = vec![0.0_f32; length as usize];
    if env.get_float_array_region(&boxes, 0, &mut values).is_err() {
        return;
    }

    let mut world = lock_world();
    let id = body_id as i64;
    if !world.body_handles.contains_key(&id) {
        return;
    }
    if let Some(old_handles) = world.environment_handles.remove(&id) {
        for handle in old_handles {
            let RapierWorld { colliders, islands, bodies, .. } = &mut *world;
            colliders.remove(handle, islands, bodies, true);
        }
    }

    let mut handles = Vec::with_capacity(values.len() / 6);
    for item in values.chunks_exact(6) {
        if item[3] <= 0.0 || item[4] <= 0.0 || item[5] <= 0.0 {
            continue;
        }
        let collider = ColliderBuilder::cuboid(item[3], item[4], item[5])
            .translation(vector![item[0], item[1], item[2]])
            .friction(0.8)
            .build();
        handles.push(world.colliders.insert(collider));
    }
    world.environment_handles.insert(id, handles);
}
