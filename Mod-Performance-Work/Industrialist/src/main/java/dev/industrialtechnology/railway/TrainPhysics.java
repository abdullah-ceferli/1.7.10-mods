package dev.industrialtechnology.railway;

public final class TrainPhysics {
    private static final double GRAVITY = 9.81;
    private static final double BRAKE_DECELERATION = 1.4;
    private static final double STANDARD_GRADE = 1.0 / 16;

    public static final class Step {
        public final double speed, force, work;

        Step(double speed, double force, double work) {
            this.speed = speed;
            this.force = force;
            this.work = work;
        }
    }

    public static Step tick(double speed, double mass, double traction, double throttle, double brake,
            double grade, double limit, boolean powered) {
        mass = Math.max(1000, mass);
        double velocity = Math.max(0, speed * 20);
        double force = powered ? Math.max(0, traction) * Math.max(0, Math.min(1, throttle)) : 0;
        if (brake >= .999) force = 0;
        double rolling = mass * GRAVITY * .0018 + .8 * velocity * velocity;
        double slopeAcceleration = GRAVITY * grade;
        double slope = mass * slopeAcceleration;
        // On steep descents, full brakes must overcome gravity and still slow the train.
        double brakeDeceleration = BRAKE_DECELERATION;
        if (grade < -STANDARD_GRADE) brakeDeceleration -= slopeAcceleration;
        double braking = mass * brakeDeceleration * Math.max(0, Math.min(1, brake));
        double demand = Math.max(0, mass * Math.max(0, limit * 20 - velocity) / .05 + rolling + slope);
        force = Math.min(force, demand);
        double next = Math.max(0, velocity + (force - rolling - slope - braking) / mass * .05);
        next = Math.min(Math.max(0, limit) * 20, next);
        double distance = (velocity + next) * .025;
        return new Step(next / 20, force, Math.max(0, force * distance));
    }

    private TrainPhysics() {}
}
