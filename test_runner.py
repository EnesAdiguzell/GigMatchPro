#!/usr/bin/env python3
"""
Nightpass Survivor Test Runner with Byte-Level Debugging
"""

import os
import sys
import subprocess
import time
import argparse
import glob
from pathlib import Path

# Configuration
SRC_DIR = "src"
OUTPUT_DIR = "output"
TESTCASE_INPUT_DIR = "testcase_inputs"
TESTCASE_OUTPUT_DIR = "testcase_outputs"
MAIN_CLASS = "Main"

class Colors:
    def __init__(self):
        if os.name == 'nt':
            try:
                import colorama
                colorama.init()
                self.enabled = True
            except ImportError:
                self.enabled = False
        else:
            self.enabled = True
    
    def __getattr__(self, name):
        colors = {
            'GREEN': '\033[0;32m',
            'RED': '\033[0;31m', 
            'YELLOW': '\033[1;33m',
            'BLUE': '\033[0;34m',
            'NC': '\033[0m'
        }
        if self.enabled and name in colors:
            return colors[name]
        return ''

colors = Colors()

def log_info(message):
    print(f"{colors.BLUE}{message}{colors.NC}")

def log_success(message):
    print(f"{colors.GREEN}{message}{colors.NC}")

def log_warning(message):
    print(f"{colors.YELLOW}{message}{colors.NC}")

def log_error(message):
    print(f"{colors.RED}{message}{colors.NC}")

def ensure_directory(path):
    Path(path).mkdir(parents=True, exist_ok=True)

def normalize_line_endings(content):
    """Normalize all line endings to Unix style (\n)"""
    return content.replace('\r\n', '\n').replace('\r', '\n')

def compare_files_ignore_line_endings(file1, file2):
    """
    Compare two files ignoring line ending differences
    Returns True if files are the same (ignoring line endings), False otherwise
    """
    try:
        with open(file1, 'r', encoding='utf-8') as f1:
            content1 = normalize_line_endings(f1.read())
        
        with open(file2, 'r', encoding='utf-8') as f2:
            content2 = normalize_line_endings(f2.read())
        
        return content1 == content2
    except UnicodeDecodeError:
        # Fallback for binary files
        with open(file1, 'rb') as f1:
            content1 = f1.read()
        with open(file2, 'rb') as f2:
            content2 = f2.read()
        return content1 == content2
    except Exception as e:
        print(f"   Comparison error: {e}")
        return False

def analyze_byte_difference(expected_file, actual_file):
    """Analyze byte-level differences between files - COMPACT OUTPUT"""
    try:
        with open(expected_file, 'rb') as f:
            expected = f.read()
        with open(actual_file, 'rb') as f:
            actual = f.read()
        
        # File size comparison
        if len(expected) != len(actual):
            print(f"   {colors.YELLOW}FILE SIZE MISMATCH:{colors.NC}")
            print(f"   Expected: {len(expected)} bytes")
            print(f"   Actual:   {len(actual)} bytes")
            print(f"   Diff:     {len(actual) - len(expected):+d} bytes")
        
        # Find first difference
        first_diff = None
        for i in range(min(len(expected), len(actual))):
            if expected[i] != actual[i]:
                first_diff = i
                break
        
        if first_diff is not None:
            print(f"\n   {colors.YELLOW}FIRST BYTE DIFFERENCE at position {first_diff}:{colors.NC}")
            
            # Show surrounding context (20 bytes before and after)
            start = max(0, first_diff - 20)
            end = min(len(expected), first_diff + 20)
            
            exp_chunk = expected[start:end]
            act_chunk = actual[start:min(len(actual), end)]
            
            print(f"   Expected: {exp_chunk.hex(' ')}")
            print(f"   Actual:   {act_chunk.hex(' ')}")
            
            # Show as text if printable
            try:
                exp_text = exp_chunk.decode('utf-8', errors='replace')
                act_text = act_chunk.decode('utf-8', errors='replace')
                print(f"   Expected (text): {repr(exp_text)}")
                print(f"   Actual (text):   {repr(act_text)}")
            except:
                pass
        
        # Check for line ending issues
        has_crlf_expected = b'\r\n' in expected
        has_crlf_actual = b'\r\n' in actual
        
        if has_crlf_expected != has_crlf_actual:
            print(f"\n   {colors.RED}LINE ENDING ISSUE DETECTED:{colors.NC}")
            print(f"   Expected has \\r\\n: {has_crlf_expected}")
            print(f"   Actual has \\r\\n:   {has_crlf_actual}")
            
            # Show normalized comparison
            print(f"\n   {colors.YELLOW}NORMALIZED COMPARISON (ignoring line endings):{colors.NC}")
            try:
                with open(expected_file, 'r', encoding='utf-8', errors='replace') as f:
                    exp_normalized = normalize_line_endings(f.read())
                with open(actual_file, 'r', encoding='utf-8', errors='replace') as f:
                    act_normalized = normalize_line_endings(f.read())
                
                if exp_normalized == act_normalized:
                    print(f"   {colors.GREEN}✓ FILES ARE IDENTICAL WHEN IGNORING LINE ENDINGS{colors.NC}")
                else:
                    print(f"   {colors.RED}✗ Files still differ after normalizing line endings{colors.NC}")
            except Exception as e:
                print(f"   Could not compare normalized: {e}")
        
        # Show first 3 lines comparison
        print(f"\n   {colors.YELLOW}FIRST 3 LINES COMPARISON:{colors.NC}")
        with open(expected_file, 'r', encoding='utf-8', errors='replace') as f:
            exp_lines = [f.readline() for _ in range(3)]
        with open(actual_file, 'r', encoding='utf-8', errors='replace') as f:
            act_lines = [f.readline() for _ in range(3)]
        
        for i, (exp, act) in enumerate(zip(exp_lines, act_lines), 1):
            exp_norm = normalize_line_endings(exp)
            act_norm = normalize_line_endings(act)
            if exp_norm != act_norm:
                print(f"   Line {i} DIFFERS:")
                print(f"   Expected: {repr(exp)}")
                print(f"   Actual:   {repr(act)}")
                print(f"   Normalized Expected: {repr(exp_norm)}")
                print(f"   Normalized Actual:   {repr(act_norm)}")
            else:
                print(f"   Line {i}: OK")
        
    except Exception as e:
        print(f"   Could not analyze: {e}")

def compile_java():
    """Compile Java sources"""
    log_info("Compiling Java sources...")
    
    if not os.path.exists(SRC_DIR):
        log_error(f"✗ Source directory '{SRC_DIR}' not found")
        return False
    
    java_files = glob.glob(os.path.join(SRC_DIR, "*.java"))
    if not java_files:
        log_error(f"✗ No Java files found in '{SRC_DIR}'")
        return False
    
    try:
        cmd = ["javac"] + [os.path.basename(f) for f in java_files]
        result = subprocess.run(cmd, cwd=SRC_DIR, capture_output=True, text=True)
        
        if result.returncode != 0:
            log_error("✗ Compilation failed:")
            if result.stderr:
                print("Compilation errors:")
                print(result.stderr)
            if result.stdout:
                print(result.stdout)
            return False
        
        log_success("✓ Compilation successful")
        return True
        
    except FileNotFoundError:
        log_error("✗ javac not found. Please ensure Java SDK is installed and in PATH")
        return False
    except Exception as e:
        log_error(f"✗ Compilation error: {e}")
        return False

def get_test_files(test_type=None):
    """Get list of test input files"""
    if not os.path.exists(TESTCASE_INPUT_DIR):
        return []
    
    pattern = "*.txt"
    if test_type:
        pattern = f"{test_type}_*.txt"
    
    input_files = glob.glob(os.path.join(TESTCASE_INPUT_DIR, pattern))
    return sorted(input_files)

def run_single_test(input_file, verbose=False, benchmark=False):
    """Run a single test case"""
    basename = os.path.splitext(os.path.basename(input_file))[0]
    expected_file = os.path.join(TESTCASE_OUTPUT_DIR, f"{basename}_output.txt")
    actual_file = os.path.join(OUTPUT_DIR, f"{basename}.txt")
    
    result = {
        'name': basename,
        'input_file': input_file,
        'expected_file': expected_file,
        'actual_file': actual_file,
        'status': 'unknown',
        'duration': 0,
        'error_message': ''
    }
    
    if not benchmark and not os.path.exists(expected_file):
        result['status'] = 'skip'
        result['error_message'] = 'No expected output file'
        return result
    
    try:
        cmd = ["java", MAIN_CLASS, f"../{input_file}", f"../{actual_file}"]
        
        start_time = time.time()
        process_result = subprocess.run(
            cmd, 
            cwd=SRC_DIR,
            capture_output=True,
            text=True,
            timeout=120
        )
        end_time = time.time()
        
        result['duration'] = end_time - start_time
        
        if process_result.returncode != 0:
            result['status'] = 'runtime_error'
            result['error_message'] = f"Exit code: {process_result.returncode}"
            if process_result.stderr:
                result['error_message'] += f"\nStderr: {process_result.stderr.strip()}"
            return result
        
        if not os.path.exists(actual_file):
            result['status'] = 'no_output'
            result['error_message'] = 'No output file generated'
            return result
        
        if benchmark:
            result['status'] = 'benchmark_complete'
        else:
            # Use our line-ending-agnostic comparison
            if compare_files_ignore_line_endings(expected_file, actual_file):
                result['status'] = 'pass'
            else:
                result['status'] = 'wrong_output'
        
        return result
        
    except subprocess.TimeoutExpired:
        result['status'] = 'timeout'
        result['error_message'] = 'Test timed out (30s limit)'
        return result
    except Exception as e:
        result['status'] = 'error'
        result['error_message'] = str(e)
        return result

def run_tests(test_type=None, verbose=False, benchmark=False):
    """Run all tests"""
    if benchmark:
        log_info("Starting benchmark execution...")
    else:
        log_info("Starting test execution...")
    
    if test_type:
        log_warning(f"Filtering tests for type: {test_type}")
    
    input_files = get_test_files(test_type)
    if not input_files:
        log_warning("⚠ No test cases found")
        return {'total': 0, 'passed': 0, 'failed': 0, 'skipped': 0, 'completed': 0}
    
    log_info(f"Testing {len(input_files)} test cases")
    print("----------------------------------------")
    
    ensure_directory(OUTPUT_DIR)
    
    results = []
    passed = 0
    failed = 0
    skipped = 0
    completed = 0
    
    for i, input_file in enumerate(input_files, 1):
        result = run_single_test(input_file, verbose, benchmark)
        results.append(result)
        
        print(f"[{i}/{len(input_files)}] Testing {result['name']} ... ", end='', flush=True)
        
        if result['status'] == 'skip':
            log_warning(f"SKIP")
            skipped += 1
            
        elif result['status'] == 'benchmark_complete':
            log_success(f"✓ {result['duration']:.3f}s")
            completed += 1
            
        elif result['status'] == 'pass':
            log_success(f"✓ PASS ({result['duration']:.1f}s)")
            passed += 1
            
        else:
            log_error(f"✗ {result['status'].upper().replace('_', ' ')}")
            failed += 1
            
            # Show detailed analysis for FIRST failure only
            if failed == 1 and result['status'] == 'wrong_output':
                print(f"\n{colors.RED}   === BYTE-LEVEL ANALYSIS (First Failed Test) ==={colors.NC}")
                analyze_byte_difference(result['expected_file'], result['actual_file'])
                print()
    
    # Summary
    print("----------------------------------------")
    log_info("Test Summary:")
    total = len(input_files)
    print(f"  Total:  {total}")
    
    if benchmark:
        print(f"  {colors.GREEN}Completed: {completed}{colors.NC}")
        print(f"  {colors.RED}Failed: {failed}{colors.NC}")
        if skipped > 0:
            print(f"  {colors.YELLOW}Skipped: {skipped}{colors.NC}")
    else:
        print(f"  {colors.GREEN}Passed: {passed}{colors.NC}")
        print(f"  {colors.RED}Failed: {failed}{colors.NC}")
        if skipped > 0:
            print(f"  {colors.YELLOW}Skipped: {skipped}{colors.NC}")
        
        if failed == 0 and total > 0:
            log_success("🎉 All tests passed!")
        elif total == 0:
            log_warning("⚠ No test cases found")
        else:
            log_error(f"❌ {failed} test(s) failed")
    
    return {
        'total': total,
        'passed': passed, 
        'failed': failed,
        'skipped': skipped,
        'completed': completed,
        'results': results
    }

def clean_outputs():
    """Clean generated files"""
    import glob
    
    for f in glob.glob(os.path.join(SRC_DIR, "*.class")):
        try:
            os.remove(f)
        except:
            pass
    
    ensure_directory(OUTPUT_DIR)
    for f in glob.glob(os.path.join(OUTPUT_DIR, "*.txt")):
        try:
            os.remove(f)
        except:
            pass

def main():
    parser = argparse.ArgumentParser(description="Test Runner with Line Ending Agnostic Comparison")
    parser.add_argument('--type', choices=['type1', 'type2'], help='Filter tests by type')
    parser.add_argument('--verbose', '-v', action='store_true', help='Show detailed output')
    parser.add_argument('--benchmark', '-b', action='store_true', help='Benchmark mode')
    
    args = parser.parse_args()
    
    script_dir = os.path.dirname(os.path.abspath(__file__))
    os.chdir(script_dir)
    
    log_info("Nightpass Survivor Test Runner - Line Ending Agnostic Mode")
    print("=" * 40)
    
    clean_outputs()
    
    if not compile_java():
        sys.exit(1)
    
    summary = run_tests(args.type, args.verbose, args.benchmark)
    
    if args.benchmark:
        sys.exit(0 if summary['completed'] > 0 or summary['total'] == 0 else 1)
    else:
        sys.exit(0 if summary['failed'] == 0 and summary['total'] > 0 else 1)

if __name__ == '__main__':
    main()