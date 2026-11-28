import sys
t=open(sys.argv[1],encoding='utf-8').read()
i=t.find(sys.argv[2]); j=t.find(sys.argv[3],i+10)
print(t[i:j] if i>=0 else 'NOTFOUND')
