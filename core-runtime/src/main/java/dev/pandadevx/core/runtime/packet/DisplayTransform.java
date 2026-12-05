package dev.pandadevx.core.runtime.packet;

/** Model translation in world-aligned axes and rotation in degrees for a fixed billboard. */
public record DisplayTransform(float x, float y, float z, float yaw, float pitch) { }
