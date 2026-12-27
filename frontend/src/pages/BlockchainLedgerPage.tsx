import React, { useEffect, useState } from 'react';
import {
  getBlockchainLedger,
  verifyBlockchainIntegrity,
  BlockchainVerificationResult,
} from '../api/nextGenApi';
import { BlockchainBlock } from '../types';
import { ShieldCheck, ShieldAlert, Cpu, RefreshCw } from 'lucide-react';

export const BlockchainLedgerPage: React.FC = () => {
  const [blocks, setBlocks] = useState<BlockchainBlock[]>([]);
  const [loading, setLoading] = useState(true);
  const [verifying, setVerifying] = useState(false);
  const [verification, setVerification] = useState<BlockchainVerificationResult | null>(null);
  const [verifyError, setVerifyError] = useState<string | null>(null);

  const loadLedger = async () => {
    setLoading(true);
    try {
      const data = await getBlockchainLedger();
      setBlocks(data);
    } catch {
      setBlocks([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadLedger();
  }, []);

  const handleVerifyChain = async () => {
    setVerifying(true);
    setVerifyError(null);
    try {
      const result = await verifyBlockchainIntegrity();
      setVerification(result);
    } catch (err: any) {
      setVerifyError(err?.response?.data?.message || err?.message || 'Verification request failed');
    } finally {
      setVerifying(false);
    }
  };

  return (
    <div className="space-y-8 py-6 max-w-7xl mx-auto px-4">
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-extrabold text-white tracking-tight flex items-center gap-3">
            <Cpu className="w-8 h-8 text-emerald-400" />
            SHA-256 Donation Audit Ledger
          </h1>
          <p className="text-slate-400 text-sm mt-1">
            Append-only cryptographic hash chain recording every donation lifecycle event (CREATED &rarr; ACCEPTED &rarr; PICKED_UP &rarr; DELIVERED)
          </p>
        </div>

        <button
          onClick={handleVerifyChain}
          disabled={verifying}
          className="px-4 py-2.5 rounded-xl bg-gradient-to-r from-emerald-600 to-indigo-600 hover:from-emerald-500 hover:to-indigo-500 disabled:opacity-60 text-white text-xs font-bold flex items-center gap-2 shadow-lg shadow-emerald-600/20 self-start md:self-auto transition-all cursor-pointer"
        >
          {verifying ? (
            <RefreshCw className="w-4 h-4 animate-spin" />
          ) : (
            <ShieldCheck className="w-4 h-4" />
          )}
          {verifying ? 'Verifying SHA-256 Hashes...' : 'Verify Chain Integrity'}
        </button>
      </div>

      {verification && (
        <div
          className={`rounded-2xl p-5 border flex items-start gap-3 shadow-sm ${
            verification.valid
              ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
              : 'bg-rose-50 border-rose-200 text-rose-800'
          }`}
        >
          {verification.valid ? (
            <ShieldCheck className="w-6 h-6 text-emerald-600 shrink-0 mt-0.5" />
          ) : (
            <ShieldAlert className="w-6 h-6 text-rose-600 shrink-0 mt-0.5" />
          )}
          <div className="space-y-1">
            <h3 className="text-sm font-extrabold">
              {verification.valid
                ? 'Chain Integrity Verified'
                : `Tampering Detected at Block #${verification.brokenAtIndex}`}
            </h3>
            <p className="text-xs font-medium">{verification.message}</p>
            <p className="text-[11px] font-mono opacity-80">
              Total Blocks Checked: {verification.totalBlocks}
              {verification.verifiedAt ? ` • Verified: ${new Date(verification.verifiedAt).toLocaleString()}` : ''}
            </p>
          </div>
        </div>
      )}

      {verifyError && (
        <div className="rounded-2xl p-4 border bg-rose-50 border-rose-200 text-rose-700 text-xs font-semibold">
          {verifyError}
        </div>
      )}

      {loading ? (
        <div className="text-center py-16 bg-slate-900/30 rounded-2xl border border-slate-800 text-slate-400 text-sm">
          Loading SHA-256 audit blocks...
        </div>
      ) : blocks.length === 0 ? (
        <div className="text-center py-16 bg-slate-900/30 rounded-2xl border border-slate-800 text-slate-400 text-sm">
          No audit blocks recorded yet. Create or update a donation to append the genesis block.
        </div>
      ) : (
        <div className="space-y-4">
          <h3 className="text-sm font-bold text-slate-300 uppercase tracking-wider">
            SHA-256 Provenance Block Stream ({blocks.length} {blocks.length === 1 ? 'Block' : 'Blocks'})
          </h3>

          <div className="space-y-4">
            {blocks.map((block) => (
              <div
                key={block.id}
                className="bg-slate-900/80 border border-slate-800 rounded-2xl p-5 space-y-3 font-mono text-xs"
              >
                <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-800 pb-2">
                  <span className="text-emerald-600 font-bold flex items-center gap-1.5">
                    <ShieldCheck className="w-4 h-4" /> BLOCK #{block.blockIndex} &mdash; {block.action}
                  </span>
                  <span className="text-slate-500 text-[11px]">
                    {new Date(block.timestamp).toLocaleString()}
                  </span>
                </div>

                <div className="space-y-1.5 text-slate-300 break-all">
                  <div>
                    <span className="text-slate-500">SHA-256 Hash:</span>{' '}
                    <span className="text-indigo-600 font-bold">{block.hash}</span>
                  </div>
                  <div>
                    <span className="text-slate-500">Previous Hash:</span>{' '}
                    <span className="text-slate-500">{block.previousHash}</span>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
