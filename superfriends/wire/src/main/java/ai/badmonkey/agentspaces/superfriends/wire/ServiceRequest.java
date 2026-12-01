package ai.badmonkey.agentspaces.superfriends.wire;

/** What every service request carries. Never subscribe to this interface; subscribe to a concrete request type. */
public interface ServiceRequest {
    String inquiryId();
    String ticker();
    String service();
}
