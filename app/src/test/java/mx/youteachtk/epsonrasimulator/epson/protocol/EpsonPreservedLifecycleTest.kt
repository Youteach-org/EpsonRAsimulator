package mx.youteachtk.epsonrasimulator.epson.protocol
import java.io.IOException
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.data.*
import mx.youteachtk.epsonrasimulator.runtime.io.*
import mx.youteachtk.epsonrasimulator.runtime.task.*
import org.junit.Assert.*
import org.junit.Test
class EpsonPreservedLifecycleTest {
 private val source="Global Preserve Integer count\nFunction main\ncount=count+1\nOut 9,count\nFend"
 private fun EpsonProjectFileStore.put(name:String,source:String) {val peer=Any();check(acquire(peer));check(commit(peer,name,source.toByteArray()));release(peer)}
 @Test fun generatedObjectsAndProjectMetadataDoNotResetButSourceAndNamedProjectChangesDo() {
  val files=EpsonProjectFileStore();files.put("main.prg",source);files.put("a.sprj","first metadata")
  val r=AppRuntimeFactory.createDefault().runtime;val c=EpsonSourceProgramController(r,files);val peer=Any()
  fun run(expected:Int) {assertTrue(c.open());assertTrue(c.start(peer,"main",resetGlobals=true));assertEquals(expected,IoRuntime.outputByte(r.state.ioState,9));assertTrue(c.closeProject())}
  run(1);files.put("main.obj","generated object one");run(2)
  files.put("main.obj","generated object two");files.put("a.sprj","changed generated metadata");run(3)
  files.put("main.prg",source+"\n' source revision");run(1)
  files.put("b.sprj","same program different project");assertFalse(c.open())
  files.put("main.prg",source+"\n' source revision");run(1)
  files.put("a.sprj","switch back");assertFalse(c.open())
  files.put("main.prg",source+"\n' source revision");run(1)
 }
 @Test fun saveFailureAtStartAndAdvanceAbortsAndRetainsLastCommittedPoseIoAndStore() {
  for(moving in listOf(false,true)) {
   val files=EpsonProjectFileStore();files.put("main.prg","Global Preserve Integer count\nFunction main\n"+(if(moving) "Go JA(20,0,0,0,0,0)\n" else "")+"count=count+1\nOut 9,52\nFend")
   val r=AppRuntimeFactory.createDefault().runtime
   r.dispatch(RuntimeCommand.SetDigitalOutput(DigitalIoAddress(73),true))
   r.setPreservedCommitHandler {_,store->if(store.read("count").toExactDouble()>0) throw IOException("disk unavailable")}
   val c=EpsonSourceProgramController(r,files);assertTrue(c.open())
   val joints=r.state.jointState;val io=r.state.ioState
   val accepted=c.start(Any(),"main",resetGlobals=true)
   if(moving) {assertTrue(accepted);r.dispatch(RuntimeCommand.AdvanceSimulation(2500))} else assertFalse(accepted)
   val task=r.state.taskState.tasks.values.single()
   assertEquals(TaskStatus.ABORTED,task.status);assertTrue(task.failureMessage.orEmpty().startsWith("Preserved persistence failed"))
   assertEquals(joints,r.state.jointState);assertEquals(io,r.state.ioState);assertNull(r.state.motionOwner);assertNull(r.state.motion);assertFalse(r.state.clockState.running)
  }
 }
 @Test fun corruptPreservedLoadRejectsBeforeRuntimeMutation() {
  val files=EpsonProjectFileStore();files.put("main.prg",source)
  val r=AppRuntimeFactory.createDefault().runtime
  val repository=object:PreservedVariableRepository {
   override fun load(projectId:String):SpelVariableStore?=throw IOException("corrupt file")
   override fun save(projectId:String,store:SpelVariableStore) {}
  }
  val c=EpsonSourceProgramController(r,files,repository);val before=r.state
  assertTrue(c.open());assertFalse(c.start(Any(),"main",resetGlobals=true));assertEquals(before,r.state)
 }
}
