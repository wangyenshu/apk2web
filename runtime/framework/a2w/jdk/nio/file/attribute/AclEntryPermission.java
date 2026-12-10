package a2w.jdk.nio.file.attribute;

/** java.nio.file.attribute.AclEntryPermission: the NFSv4 ACL permissions (RFC 3530), with the directory aliases. */
public enum AclEntryPermission {
  READ_DATA, WRITE_DATA, APPEND_DATA, READ_NAMED_ATTRS, WRITE_NAMED_ATTRS, EXECUTE, DELETE_CHILD, READ_ATTRIBUTES,
  WRITE_ATTRIBUTES, DELETE, READ_ACL, WRITE_ACL, WRITE_OWNER, SYNCHRONIZE;

  /** listing a directory: READ_DATA */
  public static final AclEntryPermission LIST_DIRECTORY = READ_DATA;
  /** adding a file to a directory: WRITE_DATA */
  public static final AclEntryPermission ADD_FILE = WRITE_DATA;
  /** adding a subdirectory: APPEND_DATA */
  public static final AclEntryPermission ADD_SUBDIRECTORY = APPEND_DATA;
}
