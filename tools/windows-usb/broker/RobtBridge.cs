using System;
using System.IO;

// Epson USB transport envelope, derived from the installed driver write worker
// and read header checks. This does not invent or execute controller commands.
public sealed class RobtBridge : IUsbBridge {
    readonly IUsbBridge wire;
    readonly byte[] input=new byte[65536], header=new byte[8];
    int position,available,headerCount,remaining;
    bool failed;
    public RobtBridge(IUsbBridge wire) { this.wire=wire; }
    public int Pull(byte[] output) {
        if(failed) throw new InvalidDataException("USB framing session failed");
        if(output==null || output.Length==0) throw new ArgumentException("Output buffer required");
        int written=0; bool fetched=false;
        try {
            while(written<output.Length) {
                if(position==available) {
                    if(fetched || written!=0) break;
                    available=wire.Pull(input);position=0;fetched=true;
                    if(available<0 || available>input.Length) throw new InvalidDataException("Invalid USB read length");
                    if(available==0) break;
                }
                if(remaining==0) {
                    int take=Math.Min(8-headerCount,available-position);
                    Buffer.BlockCopy(input,position,header,headerCount,take);
                    position+=take;headerCount+=take;
                    if(headerCount<8) continue;
                    if(header[0]!=82 || header[1]!=79 || header[2]!=66 || header[3]!=84)
                        throw new InvalidDataException("Invalid ROBT magic");
                    uint count=(uint)(header[4]|header[5]<<8|header[6]<<16|header[7]<<24);
                    if(count>100000) throw new InvalidDataException("ROBT length exceeds driver receive limit");
                    remaining=(int)count;headerCount=0;
                    continue;
                }
                int bytes=Math.Min(remaining,Math.Min(available-position,output.Length-written));
                Buffer.BlockCopy(input,position,output,written,bytes);
                position+=bytes;written+=bytes;remaining-=bytes;
            }
            return written;
        } catch { failed=true; throw; }
    }
    public bool TryPush(byte[] payload,int count) {
        if(payload==null || count<=0 || count>65528 || count>payload.Length)
            throw new InvalidDataException("ROBT payload must fit one bounded kernel write");
        var envelope=new byte[count+8];
        envelope[0]=82;envelope[1]=79;envelope[2]=66;envelope[3]=84;
        envelope[4]=(byte)count;envelope[5]=(byte)(count>>8);envelope[6]=(byte)(count>>16);envelope[7]=(byte)(count>>24);
        Buffer.BlockCopy(payload,0,envelope,8,count);
        return wire.TryPush(envelope,envelope.Length);
    }
    public void Dispose() { wire.Dispose(); }
}
