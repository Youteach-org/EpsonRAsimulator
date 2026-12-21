#include <assert.h>
#include <stdio.h>
#include <string.h>
#include "../shared/bridge_core.h"

int main(int argc, char **argv) {
    RA_RING ring = {0};
    unsigned char a[RA_CAPACITY], b[RA_CAPACITY];
    unsigned int i;
    /* Synthetic descriptors, never offered as verified Epson descriptors. */
    unsigned char profile[50] = {
        18,1,0,2,0,0,0,64,0x34,0x12,0x78,0x56,0,1,0,0,0,1,
        9,2,32,0,1,1,0,0x80,50,
        9,4,0,0,2,0xff,0,0,0,
        7,5,0x02,2,0,2,0,7,5,0x83,2,0,2,0
    };
    unsigned char in = 0, out = 0;
    if(argc==2) {
        FILE *f=NULL; unsigned char actual[51]; size_t count;
        assert(fopen_s(&f,argv[1],"rb")==0 && f);
        count=fread(actual,1,sizeof actual,f); fclose(f);
        assert(ra_profile_valid(actual,(unsigned int)count,&in,&out));
        assert(actual[8]==0xb8 && actual[9]==4 && actual[10]==0x26 && actual[11]==5);
        assert(actual[4]==255 && actual[5]==255 && actual[6]==255);
        printf("PASS: experimental profile validated; bulk IN=%02x OUT=%02x\n",in,out);
    }
    RA_SESSION session={0};
    assert(ra_session_begin(&session));
    assert(!ra_session_begin(&session));
    assert(ra_session_online(&session));
    assert(ra_session_retire(&session));
    assert(!ra_session_retire(&session));
    assert(!ra_session_begin(&session));
    ra_session_retired(&session,1);
    assert(ra_session_begin(&session));
    ra_session_failed(&session);
    assert(!ra_session_begin(&session));
    assert(!ra_session_online(&session));
    assert(!ra_lease_expired(1000,5999));
    assert(ra_lease_expired(1000,6000));
    assert(ra_lease_expired(1000,6001));
    assert(ra_profile_valid(profile, sizeof profile, &in, &out));
    assert(in == 0x83 && out == 2);
    for (i=0; i<50; ++i) assert(!ra_profile_valid(profile,i,&in,&out));
    profile[20]=31; assert(!ra_profile_valid(profile,50,&in,&out)); profile[20]=32;
    profile[45]=2; assert(!ra_profile_valid(profile,50,&in,&out)); profile[45]=0x83;
    profile[38]=0; assert(!ra_profile_valid(profile,50,&in,&out)); profile[38]=2;
    profile[14]=1; assert(!ra_profile_valid(profile,50,&in,&out)); profile[14]=0;
    for (i=0;i<RA_CAPACITY;++i) a[i]=(unsigned char)i;
    assert(ra_ring_write(&ring,a,RA_CAPACITY));
    assert(!ra_ring_write(&ring,a,1));
    assert(ra_ring_read(&ring,b,123)==123 && !memcmp(a,b,123));
    assert(ra_ring_write(&ring,a,123));
    assert(ra_ring_read(&ring,b,RA_CAPACITY)==RA_CAPACITY);
    assert(!memcmp(a+123,b,RA_CAPACITY-123));
    assert(!memcmp(a,b+RA_CAPACITY-123,123));
    assert(ra_ring_read(&ring,b,1)==0);
    assert(!ra_ring_write(&ring,a,RA_CAPACITY+1));
    assert(ra_ring_write(&ring,a,20)); ra_ring_reset(&ring);
    assert(ra_ring_read(&ring,b,RA_CAPACITY)==0);
    puts("PASS: descriptor bounds, endpoint validation, ring overflow, wrap, disconnect reset");
    return 0;
}
