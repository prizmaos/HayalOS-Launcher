import hashlib
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
import haybook_editions as e

class RecoveryTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.path=Path(self.tmp.name)
        self.good=b'verified original edition'
        self.pin=hashlib.sha256(self.good).hexdigest()
        self.index={'11':{'file':'pg11.txt','sha256':self.pin},'12':{'file':'pg12.txt','sha256':self.pin}}
        self.plan=[{'id':11},{'id':12}]
    def tearDown(self): self.tmp.cleanup()
    def test_recovers_only_exact_pinned_payload(self):
        with patch.object(e,'INDEX',self.index):
            files=e.recover_from_original_sources(self.path,self.plan,['pg11.txt','pg12.txt'],lambda row: self.good if row['id']==11 else b'changed')
            self.assertEqual(files,['pg11.txt'])
            self.assertEqual((self.path/'pg11.txt').read_bytes(),self.good)
            self.assertFalse((self.path/'pg12.txt').exists())
    def test_download_error_does_not_abort_other_editions(self):
        def fetch(row):
            if row['id']==11: raise OSError('offline')
            return self.good
        with patch.object(e,'INDEX',self.index):
            result=e.recover_from_original_sources(self.path,self.plan,['pg11.txt','pg12.txt'],fetch)
        self.assertEqual(result,['pg12.txt'])
    def test_no_duplicate_or_unpinned_names(self):
        with patch.object(e,'INDEX',self.index):
            with self.assertRaises(ValueError):e.recover_from_original_sources(self.path,self.plan,['../pg11.txt'],lambda row:self.good)
            with self.assertRaises(ValueError):e.recover_from_original_sources(self.path,self.plan+self.plan,['pg11.txt'],lambda row:self.good)
    def test_preserves_verified_existing_asset_and_rejects_conflict(self):
        with patch.object(e,'INDEX',self.index):
            self.assertEqual(e.verified_remote_assets([{'name':'pg11.txt','state':'uploaded','digest':'sha256:'+self.pin}]),{'pg11.txt'})
            for remote in [{'name':'pg11.txt','state':'uploaded','digest':'sha256:'+'0'*64},{'name':'pg11.txt','state':'uploaded'},{'name':'pg11.txt','state':'processing','digest':'sha256:'+self.pin}]:
                with self.assertRaises(ValueError):e.verified_remote_assets([remote])
    def test_partial_recovery_never_reports_complete(self):
        with patch.object(e,'INDEX',self.index),patch.object(e,'gh',side_effect=['[]',OSError('missing APK'),'','']) as gh,patch.object(e,'recover_from_original_sources',return_value=['pg11.txt']):
            (self.path/'pg11.txt').write_bytes(self.good)
            with self.assertRaisesRegex(RuntimeError,'1.*eksik.*pg12.txt'):e.publish(self.path,self.plan)
            calls=[c.args for c in gh.call_args_list]
            self.assertTrue(any(a[0]=='upload' and a[-1].endswith('pg11.txt') for a in calls))
            self.assertFalse(any('pg12.txt' in str(a) for a in calls))
if __name__=='__main__':unittest.main()
