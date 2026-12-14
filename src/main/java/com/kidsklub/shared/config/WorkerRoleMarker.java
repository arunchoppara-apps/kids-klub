package com.kidsklub.shared.config;

import org.springframework.stereotype.Component;

/** Exists only when the worker node role is active; used in role condition tests. */
@Component
@ConditionalOnWorkerRole
class WorkerRoleMarker {}