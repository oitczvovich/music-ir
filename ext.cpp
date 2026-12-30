#include <bits/stdc++.h>
using namespace std;
using U=uint64_t;
U payload(unsigned a,unsigned c){
 unsigned data=a|(c<<16)|((255-c)<<24); U x=1; int pos=0;
 for(int i=0;i<32;i++){pos+=1+((data>>i)&1);x|=U(1)<<pos;}
 return x;
}
struct Shift{U mask,obs; int base;};
int main(int argc,char**argv){
 if(argc==3){U x=payload(stoul(argv[1],0,16),stoul(argv[2],0,16));for(int i=0;i<64;i++)if(x>>i&1)cout<<i<<' ';return 0;}
 vector<vector<Shift>> groups; int n;Shift s;
 while(cin>>n){vector<Shift> g;while(n-- && cin>>s.mask>>s.obs>>s.base)g.push_back(s);groups.push_back(g);}
 if(groups.empty())return 1;
 const bool fixed=argc==2;
 const unsigned addr=fixed?stoul(argv[1],0,16):0;
 if(addr>65535)return 2;
 const int count=fixed?256:(1<<24);
 vector<int> scores(count);
 #pragma omp parallel for schedule(dynamic,256) num_threads(6)
 for(int k=0;k<count;k++){
  U x=payload(fixed?addr:(k>>8),k&255);int total=0;
  for(auto &g:groups){int best=100;for(auto &u:g){best=min(best,u.base+__builtin_popcountll((x&u.mask)^u.obs));if(!best)break;}total+=best;}
  scores[k]=total;
 }
 cout.write((char*)scores.data(),scores.size()*sizeof(int));
}
