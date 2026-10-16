import { Link } from 'react-router-dom';
import { useBranchContext } from '../hooks/useBranchContext';
import { useSession } from '../hooks/useSession';
import { Button } from './Button';

export default function BranchSelection() {
  const { branches, organization } = useSession();
  const { setSelectedBranch } = useBranchContext();

  const selectBranch = (branchId) => {
    const branch = branches.find((b) => b.id === branchId);
    if (branch) {
      setSelectedBranch(branch);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center p-4 bg-background">
      <div className="max-w-md w-full space-y-6 p-8 bg-white rounded-xl shadow-xl">
        <h2 className="text-2xl font-bold tracking-tight">Select Branch</h2>
        <p className="text-slate-600">
          Please select a branch to continue working in {organization?.name || 'this organization'}.
        </p>

        <div className="space-y-3">
          {branches.map((b) => (
            <Button
              key={b.id}
              onClick={() => selectBranch(b.id)}
              variant="default"
              className="w-full justify-start"
            >
              {b.name}
            </Button>
          ))}
        </div>
      </div>
    </div>
  );
}