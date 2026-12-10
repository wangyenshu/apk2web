package android.renderscript;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** (deprecated) Kernels connected into a graph, run together (here: in dependency order, one after another). */
@Deprecated
public final class ScriptGroup extends BaseObj {
  // ---------------------------------------------------------------- the first API: kernels and connections
  static final class Node {
    final Script.KernelID kid;
    final ArrayList<ConnectLine> in = new ArrayList<>(), out = new ArrayList<>();
    boolean seen;
    Node(Script.KernelID k) { kid = k; }
  }
  static final class ConnectLine {
    final Type type;
    final Script.KernelID from, toK;
    final Script.FieldID toF;
    Allocation allocation;
    ConnectLine(Type t, Script.KernelID from, Script.KernelID to) { type = t; this.from = from; toK = to; toF = null; }
    ConnectLine(Type t, Script.KernelID from, Script.FieldID to) { type = t; this.from = from; toK = null; toF = to; }
  }
  static final class IO {
    final Script.KernelID kid;
    Allocation allocation;
    IO(Script.KernelID k) { kid = k; }
  }
  private ArrayList<Node> mNodes;
  private IO[] mInputs, mOutputs;

  // ---------------------------------------------------------------- the second API: closures and futures
  private String mName;
  private List<Closure> mClosures;
  private List<Input> mInputs2;
  private Future[] mOutputs2;

  ScriptGroup(RenderScript rs) { super(rs); }
  ScriptGroup(RenderScript rs, String name, List<Closure> closures, List<Input> inputs, Future[] outputs) {
    super(rs);
    mName = name;
    mClosures = closures;
    mInputs2 = inputs;
    mOutputs2 = outputs;
  }

  /** runs the group of the second API with values for its inputs; answers its outputs' values */
  public Object[] execute(Object... inputs) {
    if (mClosures == null) throw new RSInvalidStateException("This group was built with ScriptGroup.Builder: use execute()");
    if (inputs.length < mInputs2.size()) {
      android.util.Log.e("ScriptGroup", this + " receives " + inputs.length + " inputs, less than expected " + mInputs2.size());
      return null;
    }
    for (int i = 0; i < mInputs2.size(); i++) {
      Object obj = inputs[i];
      if (obj instanceof Future || obj instanceof Input) {
        android.util.Log.e("ScriptGroup", this + ": input " + i + " is a future or unbound value");
        return null;
      }
      mInputs2.get(i).set(obj);
    }
    for (Closure c : mClosures) c.run();
    Object[] out = new Object[mOutputs2.length];
    for (int i = 0; i < mOutputs2.length; i++) {
      Object o = mOutputs2[i].getValue();
      if (o instanceof Input) o = ((Input) o).get();
      out[i] = o;
    }
    return out;
  }
  public void setInput(Script.KernelID s, Allocation a) {
    for (IO io : mInputs) if (io.kid == s) { io.allocation = a; return; }
    throw new RSIllegalArgumentException("Script not found");
  }
  public void setOutput(Script.KernelID s, Allocation a) {
    for (IO io : mOutputs) if (io.kid == s) { io.allocation = a; return; }
    throw new RSIllegalArgumentException("Script not found");
  }
  /** runs the kernels of the first API in dependency order */
  public void execute() {
    if (mNodes == null) throw new RSInvalidStateException("This group was built with ScriptGroup.Builder2: use execute(Object...)");
    mRS.validate();
    for (Node n : mNodes) {
      Allocation ain = null, aout = null;
      for (ConnectLine l : n.in) if (l.toK == n.kid) ain = l.allocation;
      for (IO io : mInputs) if (io.kid == n.kid) ain = io.allocation;
      for (ConnectLine l : n.out) aout = l.allocation;
      for (IO io : mOutputs) if (io.kid == n.kid) aout = io.allocation;
      // fields fed by earlier kernels
      for (ConnectLine l : n.in) if (l.toF != null) l.toF.mScript.setVar(l.toF.mSlot, l.allocation);
      n.kid.mScript.forEach(n.kid.mSlot, ain, aout, null);
    }
  }

  public static class Builder {
    private final RenderScript mRS;
    private final ArrayList<Node> mNodes = new ArrayList<>();
    private final ArrayList<ConnectLine> mLines = new ArrayList<>();
    public Builder(RenderScript rs) { mRS = rs; }
    private Node find(Script.KernelID k) {
      for (Node n : mNodes) if (n.kid == k) return n;
      return null;
    }
    private Node findField(Script.FieldID f) {
      for (Node n : mNodes) if (n.kid.mScript == f.mScript) return n;
      return null;
    }
    public Builder addKernel(Script.KernelID k) {
      if (mLines.size() != 0) throw new RSInvalidStateException("Kernels may not be added once connections exist.");
      if (find(k) != null) return this;
      mNodes.add(new Node(k));
      return this;
    }
    public Builder addConnection(Type t, Script.KernelID from, Script.FieldID to) {
      Node nf = find(from);
      if (nf == null) throw new RSInvalidStateException("From script not found.");
      Node nt = findField(to);
      if (nt == null) throw new RSInvalidStateException("To script not found.");
      ConnectLine cl = new ConnectLine(t, from, to);
      mLines.add(cl);
      nf.out.add(cl);
      nt.in.add(cl);
      return this;
    }
    public Builder addConnection(Type t, Script.KernelID from, Script.KernelID to) {
      Node nf = find(from);
      if (nf == null) throw new RSInvalidStateException("From script not found.");
      Node nt = find(to);
      if (nt == null) throw new RSInvalidStateException("To script not found.");
      ConnectLine cl = new ConnectLine(t, from, to);
      mLines.add(cl);
      nf.out.add(cl);
      nt.in.add(cl);
      return this;
    }
    private void visit(Node n, ArrayList<Node> order, java.util.HashSet<Node> stack) {
      if (stack.contains(n)) throw new RSInvalidStateException("Loops in group not allowed.");
      if (n.seen) return;
      stack.add(n);
      for (ConnectLine l : n.in) visit(find(l.from), order, stack);
      stack.remove(n);
      n.seen = true;
      order.add(n);
    }
    public ScriptGroup create() {
      if (mNodes.size() == 0) throw new RSInvalidStateException("Empty script groups are not allowed");
      for (Node n : mNodes) n.seen = false;
      ArrayList<Node> order = new ArrayList<>();
      for (Node n : mNodes) visit(n, order, new java.util.HashSet<>());
      ArrayList<IO> inputs = new ArrayList<>(), outputs = new ArrayList<>();
      for (Node n : mNodes) {
        boolean fed = false, used = false;
        for (ConnectLine l : n.in) if (l.toK == n.kid) fed = true;
        if (!n.out.isEmpty()) used = true;
        if ((n.kid.mSig & 1) != 0 && !fed) inputs.add(new IO(n.kid));
        if ((n.kid.mSig & 2) != 0 && !used) outputs.add(new IO(n.kid));
      }
      for (ConnectLine l : mLines) l.allocation = Allocation.createTyped(mRS, l.type);
      ScriptGroup sg = new ScriptGroup(mRS);
      sg.mNodes = order;
      sg.mInputs = inputs.toArray(new IO[0]);
      sg.mOutputs = outputs.toArray(new IO[0]);
      return sg;
    }
  }

  /** a value bound to a global of a closure's script */
  public static final class Binding {
    private final Script.FieldID mField;
    private final Object mValue;
    public Binding(Script.FieldID field, Object value) { mField = field; mValue = value; }
    Script.FieldID getField() { return mField; }
    Object getValue() { return mValue; }
  }
  /** the value of a closure's result or global, once the group has run */
  public static final class Future {
    Closure mClosure;
    Script.FieldID mFieldID;
    Object mValue;
    Future(Closure closure, Script.FieldID fieldID, Object value) { mClosure = closure; mFieldID = fieldID; mValue = value; }
    Closure getClosure() { return mClosure; }
    Script.FieldID getFieldID() { return mFieldID; }
    Object getValue() { return mValue; }
  }
  /** an input of a group, given at execute */
  public static final class Input {
    private Object mValue;
    Input() {}
    void set(Object value) { mValue = value; }
    Object get() { return mValue; }
  }
  static Object resolve(Object o) {
    if (o instanceof Input) return ((Input) o).get();
    if (o instanceof Future) return ((Future) o).getValue();
    return o;
  }
  /** a kernel or invocation with its arguments and global bindings */
  public static final class Closure extends BaseObj {
    private final Object[] mArgs;
    private final Script.KernelID mKernel;
    private final Script.InvokeID mInvoke;
    private final Type mReturnType;
    private final Map<Script.FieldID, Object> mBindings;
    private final HashMap<Script.FieldID, Future> mGlobalFuture = new HashMap<>();
    private Future mReturnFuture;
    Closure(RenderScript rs, Script.KernelID kid, Type returnType, Object[] args, Map<Script.FieldID, Object> globals) {
      super(rs);
      mKernel = kid; mInvoke = null; mReturnType = returnType; mArgs = args; mBindings = globals;
      mReturnFuture = new Future(this, null, null);
    }
    Closure(RenderScript rs, Script.InvokeID invoke, Object[] args, Map<Script.FieldID, Object> globals) {
      super(rs);
      mKernel = null; mInvoke = invoke; mReturnType = null; mArgs = args; mBindings = globals;
    }
    public Future getReturn() { return mReturnFuture; }
    public Future getGlobal(Script.FieldID field) {
      Future f = mGlobalFuture.get(field);
      if (f == null) {
        Object obj = mBindings.get(field);
        if (obj instanceof Future) obj = ((Future) obj).getValue();
        f = new Future(this, field, obj);
        mGlobalFuture.put(field, f);
      }
      return f;
    }
    void run() {
      Script s = mKernel != null ? mKernel.mScript : mInvoke.mScript;
      for (Map.Entry<Script.FieldID, Object> b : mBindings.entrySet()) {
        Object v = resolve(b.getValue());
        if (v instanceof BaseObj) s.setVar(b.getKey().mSlot, (BaseObj) v);
        else if (v instanceof Integer) s.setVar(b.getKey().mSlot, (Integer) v);
        else if (v instanceof Long) s.setVar(b.getKey().mSlot, (Long) v);
        else if (v instanceof Float) s.setVar(b.getKey().mSlot, (Float) v);
        else if (v instanceof Double) s.setVar(b.getKey().mSlot, (Double) v);
        else if (v instanceof Boolean) s.setVar(b.getKey().mSlot, (Boolean) v);
      }
      if (mKernel != null) {
        ArrayList<Allocation> ins = new ArrayList<>();
        for (Object a : mArgs) {
          Object v = resolve(a);
          if (!(v instanceof Allocation)) throw new RSIllegalArgumentException("Kernel arguments must be allocations");
          ins.add((Allocation) v);
        }
        Allocation ret = mReturnType == null ? null : Allocation.createTyped(mRS, mReturnType);
        s.forEach(mKernel.mSlot, ins.isEmpty() ? null : ins.toArray(new Allocation[0]), ret, null, null);
        mReturnFuture.mValue = ret;
      } else {
        s.invoke(mInvoke.mSlot);
      }
      for (Map.Entry<Script.FieldID, Future> g : mGlobalFuture.entrySet()) g.getValue().mValue = s.varObject(g.getKey().mSlot);
    }
    @Override protected void finalize() throws Throwable { super.finalize(); }
  }

  public static final class Builder2 {
    private final RenderScript mRS;
    private List<Closure> mClosures = new ArrayList<>();
    private List<Input> mInputs = new ArrayList<>();
    public Builder2(RenderScript rs) { mRS = rs; }
    public Input addInput() {
      Input unbound = new Input();
      mInputs.add(unbound);
      return unbound;
    }
    private static boolean separate(Object[] argsAndBindings, ArrayList<Object> args, Map<Script.FieldID, Object> bindings) {
      int i = 0;
      for (; i < argsAndBindings.length; i++) {
        if (argsAndBindings[i] instanceof Binding) break;
        args.add(argsAndBindings[i]);
      }
      for (; i < argsAndBindings.length; i++) {
        if (!(argsAndBindings[i] instanceof Binding)) return false;
        Binding b = (Binding) argsAndBindings[i];
        bindings.put(b.getField(), b.getValue());
      }
      return true;
    }
    public Closure addKernel(Script.KernelID k, Type returnType, Object... argsAndBindings) {
      ArrayList<Object> args = new ArrayList<>();
      Map<Script.FieldID, Object> bindings = new HashMap<>();
      if (!separate(argsAndBindings, args, bindings)) return null;
      Closure c = new Closure(mRS, k, returnType, args.toArray(), bindings);
      mClosures.add(c);
      return c;
    }
    public Closure addInvoke(Script.InvokeID invoke, Object... argsAndBindings) {
      ArrayList<Object> args = new ArrayList<>();
      Map<Script.FieldID, Object> bindings = new HashMap<>();
      if (!separate(argsAndBindings, args, bindings)) return null;
      Closure c = new Closure(mRS, invoke, args.toArray(), bindings);
      mClosures.add(c);
      return c;
    }
    public ScriptGroup create(String name, Future... outputs) {
      if (name == null || name.isEmpty() || name.length() > 100 || !name.equals(name.replaceAll("[^a-zA-Z0-9-]", "_"))) {
        throw new RSIllegalArgumentException("invalid script group name");
      }
      ScriptGroup ret = new ScriptGroup(mRS, name, mClosures, mInputs, outputs);
      mClosures = new ArrayList<>();
      mInputs = new ArrayList<>();
      return ret;
    }
  }
  @Override public void destroy() {
    super.destroy();
    if (mClosures != null) for (Closure c : mClosures) if (!c.isDestroyed()) c.destroy();
  }
}
