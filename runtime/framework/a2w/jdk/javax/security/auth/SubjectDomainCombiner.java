package a2w.jdk.javax.security.auth;

import a2w.jdk.security.ProtectionDomain;

/** javax.security.auth.SubjectDomainCombiner: as on Android (no SecurityManager), it combines nothing. */
public class SubjectDomainCombiner implements a2w.jdk.security.DomainCombiner {
  private final Subject subject;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SubjectDomainCombiner(a2w.Hidden hidden) { subject = null; }
  public SubjectDomainCombiner(Subject subject) { this.subject = subject; }
  public Subject getSubject() { return subject; }
  public ProtectionDomain[] combine(ProtectionDomain[] currentDomains, ProtectionDomain[] assignedDomains) { return null; }
}
